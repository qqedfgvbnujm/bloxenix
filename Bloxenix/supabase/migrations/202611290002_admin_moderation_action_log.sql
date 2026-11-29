-- Secure moderation access and auditable admin actions.
-- Apply after 202611290001_supabase_auth_profiles.sql.

create or replace function public.bloxenix_is_admin()
returns boolean
language sql stable security definer
set search_path = public, pg_temp
as $$
    select exists (
        select 1 from public.users
        where id = auth.uid() and coalesce("isAdmin", false)
    );
$$;

create or replace function public.bloxenix_is_moderator()
returns boolean
language sql stable security definer
set search_path = public, pg_temp
as $$
    select exists (
        select 1 from public.users
        where id = auth.uid() and coalesce("isModerator", false)
    );
$$;

create or replace function public.bloxenix_can_manage_users()
returns boolean
language sql stable security definer
set search_path = public, pg_temp
as $$
    select public.bloxenix_is_admin() or public.bloxenix_is_moderator();
$$;

revoke all on function public.bloxenix_is_admin() from public;
revoke all on function public.bloxenix_is_moderator() from public;
revoke all on function public.bloxenix_can_manage_users() from public;
grant execute on function public.bloxenix_is_admin() to authenticated;
grant execute on function public.bloxenix_is_moderator() to authenticated;
grant execute on function public.bloxenix_can_manage_users() to authenticated;

drop policy if exists "Users can read own profile" on public.users;
drop policy if exists "Users can update own profile" on public.users;
drop policy if exists "Admins and moderators can read profiles" on public.users;
drop policy if exists "Users and moderators can read profiles" on public.users;
drop policy if exists "Users can read own profile" on public.users;
drop policy if exists "Admins and moderators can update profiles" on public.users;
drop policy if exists "Users and moderators can update profiles" on public.users;

create policy "Users can read own profile"
    on public.users for select to authenticated
    using (auth.uid() = id);

create policy "Users and moderators can update profiles"
    on public.users for update to authenticated
    using (auth.uid() = id or public.bloxenix_can_manage_users())
    with check (auth.uid() = id or public.bloxenix_can_manage_users());

-- Moderators may freeze accounts. Only admins may change privileged or economic fields.
create or replace function public.bloxenix_protect_profile_privileges()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    caller_is_admin boolean := public.bloxenix_is_admin();
    caller_is_moderator boolean := public.bloxenix_is_moderator();
begin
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
    elsif caller_is_moderator and not caller_is_admin then
        if new."isFrozen" is distinct from old."isFrozen"
           and (to_jsonb(new) - 'isFrozen') = (to_jsonb(old) - 'isFrozen') then
            return new;
        end if;
        raise exception 'Moderators may only change account freeze status';
    elsif not caller_is_admin then
        raise exception 'Insufficient privileges to update another profile';
    end if;
    return new;
end;
$$;

drop trigger if exists bloxenix_protect_profile_privileges_trigger on public.users;
create trigger bloxenix_protect_profile_privileges_trigger
before update on public.users
for each row execute function public.bloxenix_protect_profile_privileges();


-- Moderation gets only the columns needed by the user-management screen.
-- This view is intentionally not a general-purpose user profile endpoint.
create or replace view public.moderation_profiles
with (security_barrier = true)
as
select
    id, username, nickname, "avatarUrl", verified, "isAdmin", "isModerator",
    "isAppSupporter", "isSubscribed", "isFrozen",
    case when public.bloxenix_is_admin() then bloxys else 0 end as bloxys,
    case when public.bloxenix_is_admin() then "isBloxysUnlimited" else false end as "isBloxysUnlimited"
from public.users
where public.bloxenix_can_manage_users()
  and id <> auth.uid();

grant select on public.moderation_profiles to authenticated;

create table if not exists public.bans (
    id uuid primary key default gen_random_uuid(),
    "userId" uuid not null references public.users(id) on delete cascade,
    "actorId" uuid not null references public.users(id),
    "durationLabel" text not null,
    reason text not null,
    comment text not null default '',
    "createdAt" bigint not null,
    "bannedUntil" bigint not null
);

alter table public.bans enable row level security;
drop policy if exists "Moderators can view bans" on public.bans;
drop policy if exists "Moderators can create bans" on public.bans;
create policy "Moderators can view bans"
    on public.bans for select to authenticated
    using (public.bloxenix_can_manage_users());
create policy "Moderators can create bans"
    on public.bans for insert to authenticated
    with check (
        public.bloxenix_can_manage_users()
        and "actorId" = auth.uid()
        and (public.bloxenix_is_admin() or "durationLabel" <> 'Account deletion')
    );
grant select, insert on public.bans to authenticated;
revoke update, delete on public.bans from anon, authenticated;

create table if not exists public.admin_action_logs (
    id uuid primary key default gen_random_uuid(),
    actor_id uuid references public.users(id) on delete set null,
    actor_nickname text not null,
    actor_role text not null check (actor_role in ('Admin', 'Moderator')),
    action_type text not null,
    target_id uuid,
    title text not null,
    old_values jsonb not null default '{}'::jsonb,
    new_values jsonb not null default '{}'::jsonb,
    created_at timestamptz not null default now(),
    reversed_at timestamptz,
    reversed_by uuid references public.users(id) on delete set null,
    reversible boolean not null default false
);

create index if not exists admin_action_logs_created_at_idx
    on public.admin_action_logs (created_at desc);
create index if not exists admin_action_logs_target_id_idx
    on public.admin_action_logs (target_id);

alter table public.admin_action_logs enable row level security;
drop policy if exists "Moderators can read recent action logs" on public.admin_action_logs;
create policy "Moderators can read recent action logs"
    on public.admin_action_logs for select to authenticated
    using (public.bloxenix_can_manage_users());
grant select on public.admin_action_logs to authenticated;
revoke insert, update, delete on public.admin_action_logs from anon, authenticated;

create or replace function public.bloxenix_log_user_moderation()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    actor_record record;
    old_json jsonb := to_jsonb(old);
    new_json jsonb := to_jsonb(new);
    field_name text;
    action_label text;
begin
    if current_setting('bloxenix.reversing_action', true) = 'true' then
        return new;
    end if;

    if auth.uid() is null or not public.bloxenix_can_manage_users() then
        return new;
    end if;

    select nickname, case when coalesce("isAdmin", false) then 'Admin' else 'Moderator' end as role
      into actor_record
      from public.users where id = auth.uid();

    foreach field_name in array array['isFrozen', 'verified', 'isModerator', 'isAppSupporter', 'bloxys'] loop
        if (old_json -> field_name) is distinct from (new_json -> field_name) then
            action_label := case field_name
                when 'isFrozen' then case when new."isFrozen" then 'Froze account' else 'Unfroze account' end
                when 'verified' then case when new.verified then 'Verified user' else 'Removed verification' end
                when 'isModerator' then case when new."isModerator" then 'Promoted to Moderator' else 'Removed Moderator' end
                when 'isAppSupporter' then case when new."isAppSupporter" then 'Granted App Supporter' else 'Removed App Supporter' end
                when 'bloxys' then 'Changed Bloxys balance'
                else 'Updated user'
            end;

            insert into public.admin_action_logs (
                actor_id, actor_nickname, actor_role, action_type,
                target_id, title, old_values, new_values, reversible
            ) values (
                auth.uid(),
                coalesce(actor_record.nickname, 'Unknown'),
                actor_record.role,
                field_name,
                new.id,
                action_label || ' · ' || new.id::text,
                jsonb_build_object(field_name, old_json -> field_name),
                jsonb_build_object(field_name, new_json -> field_name),
                true
            );
        end if;
    end loop;
    return new;
end;
$$;

drop trigger if exists bloxenix_log_user_moderation_trigger on public.users;
create trigger bloxenix_log_user_moderation_trigger
after update on public.users
for each row execute function public.bloxenix_log_user_moderation();

create or replace function public.bloxenix_log_ban_creation()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    actor_record record;
    target_name text;
begin
    select nickname, case when coalesce("isAdmin", false) then 'Admin' else 'Moderator' end as role
      into actor_record from public.users where id = new."actorId";
    select coalesce(nickname, username, new."userId"::text)
      into target_name from public.users where id = new."userId";

    insert into public.admin_action_logs (
        actor_id, actor_nickname, actor_role, action_type,
        target_id, title, old_values, new_values, reversible
    ) values (
        new."actorId", coalesce(actor_record.nickname, 'Unknown'),
        coalesce(actor_record.role, 'Moderator'), 'ban',
        new."userId",
        case when new."durationLabel" = 'Warning'
             then 'Warned ' || coalesce(target_name, new."userId"::text)
             else 'Banned ' || coalesce(target_name, new."userId"::text) end,
        '{}'::jsonb,
        jsonb_build_object('ban_id', new.id, 'banned_until', new."bannedUntil"),
        false
    );
    return new;
end;
$$;

drop trigger if exists bloxenix_log_ban_creation_trigger on public.bans;
create trigger bloxenix_log_ban_creation_trigger
after insert on public.bans
for each row execute function public.bloxenix_log_ban_creation();

create or replace function public.bloxenix_reverse_admin_action(action_id uuid)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    action_record public.admin_action_logs%rowtype;
    target_record public.users%rowtype;
    field_name text;
    previous_value jsonb;
begin
    if not public.bloxenix_can_manage_users() then
        raise exception 'Insufficient privileges';
    end if;

    select * into action_record
      from public.admin_action_logs
      where id = action_id
      for update;

    if not found or action_record.created_at < now() - interval '24 hours' then
        raise exception 'Action is unavailable or older than 24 hours';
    end if;
    if not action_record.reversible or action_record.reversed_at is not null then
        raise exception 'Action cannot be reversed';
    end if;
    if action_record.actor_role = 'Admin' and not public.bloxenix_is_admin() then
        raise exception 'Only an admin can reverse an admin action';
    end if;

    field_name := action_record.action_type;
    previous_value := action_record.old_values -> field_name;

    select * into target_record
      from public.users
      where id = action_record.target_id
      for update;
    if not found then
        raise exception 'Target account no longer exists';
    end if;
    if (to_jsonb(target_record) -> field_name) is distinct from (action_record.new_values -> field_name) then
        raise exception 'Target value changed after this action; reversal is unsafe';
    end if;

    if field_name <> 'isFrozen' and not public.bloxenix_is_admin() then
        raise exception 'Only an admin can reverse this action';
    end if;

    perform set_config('bloxenix.reversing_action', 'true', true);
    if field_name = 'isFrozen' then
        update public.users set "isFrozen" = (previous_value #>> '{}')::boolean
          where id = action_record.target_id;
    elsif field_name = 'verified' then
        update public.users set verified = (previous_value #>> '{}')::boolean
          where id = action_record.target_id;
    elsif field_name = 'isModerator' then
        update public.users set "isModerator" = (previous_value #>> '{}')::boolean
          where id = action_record.target_id;
    elsif field_name = 'isAppSupporter' then
        update public.users set "isAppSupporter" = (previous_value #>> '{}')::boolean
          where id = action_record.target_id;
    elsif field_name = 'bloxys' then
        update public.users set bloxys = (previous_value #>> '{}')::numeric
          where id = action_record.target_id;
    else
        raise exception 'Unsupported action type';
    end if;

    if not found then
        raise exception 'Target account no longer exists';
    end if;

    update public.admin_action_logs
       set reversed_at = now(), reversed_by = auth.uid()
     where id = action_record.id;
end;
$$;

revoke all on function public.bloxenix_reverse_admin_action(uuid) from public;
grant execute on function public.bloxenix_reverse_admin_action(uuid) to authenticated;
