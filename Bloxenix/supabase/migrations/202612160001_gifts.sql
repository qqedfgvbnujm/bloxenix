-- Bloxenix gifts: buy Bloxys or a subscription for another account.
--
-- Flow:
--   1. Sender enters a username or UID -> bloxenix_find_gift_recipient() checks the account.
--   2. Sender pays (Google Play) -> bloxenix_create_gift() stores a pending gift and
--      sends the recipient a "gift" notification.
--   3. Recipient accepts or declines -> bloxenix_respond_gift().
--        accept  : Bloxys / subscription time is credited to the recipient.
--        decline : the same Bloxys / subscription time is credited back to the sender.
--
-- Balances are protected by bloxenix_protect_profile_privileges(), so every credit
-- happens inside SECURITY DEFINER functions with a transaction-local trusted flag.

create extension if not exists pgcrypto;

-- ---------------------------------------------------------------------------
-- Allow trusted server functions to change protected profile fields.
-- Clients cannot call set_config through PostgREST, only exposed RPCs.
-- ---------------------------------------------------------------------------
create or replace function public.bloxenix_protect_profile_privileges()
returns trigger
language plpgsql
set search_path = public
as $$
begin
    if coalesce(current_setting('bloxenix.trusted_write', true), '') = 'on' then
        return new;
    end if;
    if auth.uid() = old.id then
        new."isAdmin" := old."isAdmin";
        new."isModerator" := old."isModerator";
        new.verified := old.verified;
        new."isBloxysUnlimited" := old."isBloxysUnlimited";
        new."isFrozen" := old."isFrozen";
        new."isGuest" := old."isGuest";
        new.bloxys := old.bloxys;
        new.experience := old.experience;
        new."isSubscribed" := old."isSubscribed";
        new."isAppSupporter" := old."isAppSupporter";
        new."subscriptionEndDate" := old."subscriptionEndDate";
        new."spinPasses" := old."spinPasses";
        new.invincible := old.invincible;
        new."streakCount" := old."streakCount";
        new."streakLastDate" := old."streakLastDate";
        new."lastBloxysResetMonth" := old."lastBloxysResetMonth";
        new."lastDailyLogin" := old."lastDailyLogin";
        new."loginDayCount" := old."loginDayCount";
        new."unlockedGameIds" := old."unlockedGameIds";
        new."gameTickets" := old."gameTickets";
    end if;
    return new;
end;
$$;

-- ---------------------------------------------------------------------------
-- Notifications table (used by NotificationsActivity). Created only if missing.
-- ---------------------------------------------------------------------------
create table if not exists public.notifications (
    id uuid primary key default gen_random_uuid(),
    "userId" uuid not null references public.users(id) on delete cascade,
    category text not null default 'general',
    title text not null default '',
    body text not null default '',
    "createdAt" bigint not null default 0,
    read boolean not null default false,
    "relatedSubscriptionAmount" double precision not null default 0
);

alter table public.notifications add column if not exists "giftId" text not null default '';
alter table public.notifications add column if not exists "giftStatus" text not null default '';

alter table public.notifications enable row level security;

drop policy if exists "Users read own notifications" on public.notifications;
create policy "Users read own notifications"
    on public.notifications for select to authenticated
    using (auth.uid()::text = "userId"::text);

drop policy if exists "Users update own notifications" on public.notifications;
create policy "Users update own notifications"
    on public.notifications for update to authenticated
    using (auth.uid()::text = "userId"::text)
    with check (auth.uid()::text = "userId"::text);

grant select, update on public.notifications to authenticated;

-- ---------------------------------------------------------------------------
-- Gifts table. Clients can only read their own gifts; all writes go through RPCs.
-- ---------------------------------------------------------------------------
create table if not exists public.gifts (
    id uuid primary key default gen_random_uuid(),
    "senderId" uuid not null references public.users(id) on delete cascade,
    "recipientId" uuid not null references public.users(id) on delete cascade,
    "giftType" text not null check ("giftType" in ('currency', 'subscription')),
    "productId" text not null,
    "bloxysAmount" numeric not null default 0,
    "durationMonths" integer not null default 0,
    status text not null default 'pending' check (status in ('pending', 'accepted', 'declined')),
    "purchaseToken" text not null unique,
    "createdAt" bigint not null default 0,
    "resolvedAt" bigint not null default 0,
    check ("senderId" <> "recipientId")
);

create index if not exists gifts_recipient_status_idx on public.gifts ("recipientId", status);
create index if not exists gifts_sender_idx on public.gifts ("senderId");

alter table public.gifts enable row level security;

drop policy if exists "Gift parties can read gifts" on public.gifts;
create policy "Gift parties can read gifts"
    on public.gifts for select to authenticated
    using (auth.uid() = "senderId" or auth.uid() = "recipientId");

grant select on public.gifts to authenticated;
revoke insert, update, delete on public.gifts from anon, authenticated;

-- ---------------------------------------------------------------------------
-- Server-side product catalog (must match BillingManager offers).
-- ---------------------------------------------------------------------------
create or replace function public.bloxenix_gift_catalog(p_product_id text)
returns table (gift_type text, bloxys_amount numeric, duration_months integer)
language sql
immutable
as $$
    select * from (values
        ('150_bl',   'currency',     150::numeric,   0),
        ('500_bl',   'currency',     500::numeric,   0),
        ('1000_bl',  'currency',     1000::numeric,  0),
        ('2500_bl',  'currency',     2500::numeric,  0),
        ('5000_bl',  'currency',     5000::numeric,  0),
        ('10000_bl', 'currency',     10000::numeric, 0),
        ('1_month',  'subscription', 0::numeric,     1),
        ('6_months', 'subscription', 0::numeric,     6),
        ('1_year',   'subscription', 0::numeric,     12)
    ) as c(product_id, gift_type, bloxys_amount, duration_months)
    where c.product_id = p_product_id;
$$;

-- ---------------------------------------------------------------------------
-- 1. Check that the recipient account exists (by username, @username or UID).
--    Works for private accounts too, but exposes only public-safe fields.
-- ---------------------------------------------------------------------------
create or replace function public.bloxenix_find_gift_recipient(p_query text)
returns table (id uuid, username text, nickname text, "avatarUrl" text)
language plpgsql
stable
security definer
set search_path = public
as $$
declare
    q text := btrim(coalesce(p_query, ''));
begin
    if auth.uid() is null then
        raise exception 'Not authenticated';
    end if;
    if q = '' then
        return;
    end if;
    q := ltrim(q, '@');

    return query
    select u.id, u.username, u.nickname, u."avatarUrl"
    from public.users u
    where (u.id::text = lower(q) or lower(u.username) = lower(q))
      and coalesce(u."isGuest", false) = false
      and coalesce(u."isFrozen", false) = false
    limit 1;
end;
$$;

revoke all on function public.bloxenix_find_gift_recipient(text) from public, anon;
grant execute on function public.bloxenix_find_gift_recipient(text) to authenticated;

-- ---------------------------------------------------------------------------
-- 2. Register a paid gift and notify the recipient.
--    p_purchase_token is unique, so one payment can create only one gift.
--    TODO before production: verify the token with the Google Play Developer API
--    in an Edge Function and call this function only from there.
-- ---------------------------------------------------------------------------
create or replace function public.bloxenix_create_gift(
    p_recipient_id uuid,
    p_product_id text,
    p_purchase_token text
)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
    sender_id uuid := auth.uid();
    sender_name text;
    item record;
    new_gift_id uuid;
    now_ms bigint := (extract(epoch from clock_timestamp()) * 1000)::bigint;
    gift_label text;
begin
    if sender_id is null then
        raise exception 'Not authenticated';
    end if;
    if p_recipient_id is null or p_recipient_id = sender_id then
        raise exception 'You cannot send a gift to yourself';
    end if;
    if coalesce(btrim(p_purchase_token), '') = '' then
        raise exception 'Missing purchase token';
    end if;

    select * into item from public.bloxenix_gift_catalog(p_product_id);
    if not found then
        raise exception 'Unknown product';
    end if;

    if not exists (
        select 1 from public.users
        where id = p_recipient_id
          and coalesce("isGuest", false) = false
          and coalesce("isFrozen", false) = false
    ) then
        raise exception 'Recipient account not found';
    end if;

    select username into sender_name from public.users where id = sender_id;

    insert into public.gifts (
        "senderId", "recipientId", "giftType", "productId",
        "bloxysAmount", "durationMonths", "purchaseToken", "createdAt"
    ) values (
        sender_id, p_recipient_id, item.gift_type, p_product_id,
        item.bloxys_amount, item.duration_months, p_purchase_token, now_ms
    )
    returning id into new_gift_id;

    gift_label := case
        when item.gift_type = 'currency' then item.bloxys_amount::bigint || ' Bloxys'
        when item.duration_months = 12 then 'Subscription (1 year)'
        when item.duration_months = 1 then 'Subscription (1 month)'
        else 'Subscription (' || item.duration_months || ' months)'
    end;

    insert into public.notifications ("userId", category, title, body, "createdAt", read, "giftId", "giftStatus")
    values (
        p_recipient_id,
        'gift',
        'You received a gift!',
        '@' || coalesce(sender_name, 'someone') || ' sent you ' || gift_label || '. Accept it or decline to return it to the sender.',
        now_ms,
        false,
        new_gift_id::text,
        'pending'
    );

    return new_gift_id;
end;
$$;

revoke all on function public.bloxenix_create_gift(uuid, text, text) from public, anon;
grant execute on function public.bloxenix_create_gift(uuid, text, text) to authenticated;

-- ---------------------------------------------------------------------------
-- 3. Accept or decline a pending gift.
-- ---------------------------------------------------------------------------
create or replace function public.bloxenix_respond_gift(p_gift_id uuid, p_accept boolean)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
    me uuid := auth.uid();
    g public.gifts%rowtype;
    target uuid;
    now_ms bigint := (extract(epoch from clock_timestamp()) * 1000)::bigint;
    month_ms bigint := 30::bigint * 24 * 60 * 60 * 1000;
    new_status text;
    recipient_name text;
    gift_label text;
begin
    if me is null then
        raise exception 'Not authenticated';
    end if;

    select * into g from public.gifts where id = p_gift_id for update;
    if not found or g."recipientId" <> me then
        raise exception 'Gift not found';
    end if;
    if g.status <> 'pending' then
        raise exception 'Gift was already %', g.status;
    end if;

    target := case when p_accept then g."recipientId" else g."senderId" end;
    new_status := case when p_accept then 'accepted' else 'declined' end;

    perform set_config('bloxenix.trusted_write', 'on', true);

    if g."giftType" = 'currency' then
        update public.users
        set bloxys = coalesce(bloxys, 0) + g."bloxysAmount"
        where id = target;
    else
        update public.users
        set "isSubscribed" = true,
            "subscriptionEndDate" = greatest(coalesce("subscriptionEndDate", 0), now_ms)
                                    + g."durationMonths" * month_ms
        where id = target;
    end if;

    perform set_config('bloxenix.trusted_write', 'off', true);

    update public.gifts set status = new_status, "resolvedAt" = now_ms where id = g.id;

    update public.notifications
    set "giftStatus" = new_status, read = true
    where "giftId" = g.id::text;

    select username into recipient_name from public.users where id = g."recipientId";
    gift_label := case
        when g."giftType" = 'currency' then g."bloxysAmount"::bigint || ' Bloxys'
        else 'a ' || g."durationMonths" || '-month subscription'
    end;

    insert into public.notifications ("userId", category, title, body, "createdAt", read, "giftId", "giftStatus")
    values (
        g."senderId",
        'giftResult',
        case when p_accept then 'Gift accepted' else 'Gift declined' end,
        case when p_accept
            then '@' || coalesce(recipient_name, 'user') || ' accepted your gift of ' || gift_label || '.'
            else '@' || coalesce(recipient_name, 'user') || ' declined your gift. ' || gift_label || ' was returned to your account.'
        end,
        now_ms,
        false,
        g.id::text,
        new_status
    );

    return new_status;
end;
$$;

revoke all on function public.bloxenix_respond_gift(uuid, boolean) from public, anon;
grant execute on function public.bloxenix_respond_gift(uuid, boolean) to authenticated;
