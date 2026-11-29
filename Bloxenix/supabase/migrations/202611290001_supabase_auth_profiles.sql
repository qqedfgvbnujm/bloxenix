-- Bloxenix Supabase Auth profile foundation.
-- Apply this migration in the Supabase SQL Editor before enabling app registration.

create table if not exists public.users (
    id uuid primary key references auth.users(id) on delete cascade,
    username text not null unique,
    nickname text not null default '',
    email text,
    "birthDate" bigint not null default 0,
    "createdAt" bigint not null default 0,
    "lastActiveAt" bigint not null default 0,
    bloxys numeric not null default 0,
    experience bigint not null default 0,
    "isGuest" boolean not null default false,
    "isAdmin" boolean not null default false,
    "isModerator" boolean not null default false,
    verified boolean not null default false,
    "isSubscribed" boolean not null default false,
    "isAppSupporter" boolean not null default false,
    "isBloxysUnlimited" boolean not null default false,
    "isFrozen" boolean not null default false,
    "spinPasses" integer not null default 10,
    "recentGameIds" text[] not null default array[]::text[],
    "avatarUrl" text not null default '',
    "isPrivateAccount" boolean not null default false,
    "interfaceLanguage" text not null default 'English',
    "gameLanguage" text not null default 'English',
    region text not null default '',
    "avatarColorHex" text not null default '#1E88E5',
    "skinColorHex" text not null default '#FFCC80',
    "autoPaySubscription" boolean not null default false,
    "headColorHex" text not null default '#FFCC80',
    "torsoColorHex" text not null default '#1E88E5',
    "leftArmColorHex" text not null default '#FFCC80',
    "rightArmColorHex" text not null default '#FFCC80',
    "leftLegColorHex" text not null default '#1E88E5',
    "rightLegColorHex" text not null default '#1E88E5',
    "equippedHeadPartId" text not null default '',
    "equippedTorsoPartId" text not null default '',
    "equippedLeftArmPartId" text not null default '',
    "equippedRightArmPartId" text not null default '',
    "equippedLeftLegPartId" text not null default '',
    "equippedRightLegPartId" text not null default '',
    "equippedHatId" text not null default '',
    "equippedFaceId" text not null default '',
    "equippedShirtId" text not null default '',
    "equippedPantsId" text not null default '',
    "equippedGearId" text not null default '',
    invincible boolean not null default false,
    "friendIds" text[] not null default array[]::text[],
    "likedGameIds" text[] not null default array[]::text[],
    "dislikedGameIds" text[] not null default array[]::text[],
    "blockedUserIds" text[] not null default array[]::text[],
    "streakCount" integer not null default 0,
    "streakLastDate" bigint not null default 0,
    "lastUsernameChange" bigint not null default 0,
    "lastNicknameChange" bigint not null default 0,
    "subscriptionEndDate" bigint not null default 0,
    "lastBloxysResetMonth" text not null default '',
    "lastDailyLogin" bigint not null default 0,
    "loginDayCount" integer not null default 0,
    "unlockedGameIds" text[] not null default array[]::text[],
    "gameTickets" jsonb not null default '{}'::jsonb
);

-- Existing empty text-ID tables can be converted safely. Refuse to rewrite a table
-- containing records or non-UUID IDs.
do $$
declare
    id_type text;
    row_count bigint;
begin
    select data_type into id_type
    from information_schema.columns
    where table_schema = 'public' and table_name = 'users' and column_name = 'id';

    if id_type is not null and id_type <> 'uuid' then
        execute 'select count(*) from public.users' into row_count;
        if row_count > 0 then
            raise exception 'public.users is not empty; refusing to convert its id column';
        end if;
        alter table public.users alter column id drop default;
        alter table public.users alter column id type uuid using nullif(id::text, '')::uuid;
    end if;
end $$;

alter table public.users
    add column if not exists id uuid,
    add column if not exists username text,
    add column if not exists nickname text not null default '',
    add column if not exists email text,
    add column if not exists "birthDate" bigint not null default 0,
    add column if not exists "createdAt" bigint not null default 0,
    add column if not exists "lastActiveAt" bigint not null default 0,
    add column if not exists bloxys numeric not null default 0,
    add column if not exists experience bigint not null default 0,
    add column if not exists "isGuest" boolean not null default false,
    add column if not exists "isAdmin" boolean not null default false,
    add column if not exists "isModerator" boolean not null default false,
    add column if not exists verified boolean not null default false,
    add column if not exists "isSubscribed" boolean not null default false,
    add column if not exists "isAppSupporter" boolean not null default false,
    add column if not exists "isBloxysUnlimited" boolean not null default false,
    add column if not exists "isFrozen" boolean not null default false,
    add column if not exists "spinPasses" integer not null default 10,
    add column if not exists "recentGameIds" text[] not null default array[]::text[],
    add column if not exists "avatarUrl" text not null default '',
    add column if not exists "isPrivateAccount" boolean not null default false,
    add column if not exists "interfaceLanguage" text not null default 'English',
    add column if not exists "gameLanguage" text not null default 'English',
    add column if not exists region text not null default '',
    add column if not exists "avatarColorHex" text not null default '#1E88E5',
    add column if not exists "skinColorHex" text not null default '#FFCC80',
    add column if not exists "autoPaySubscription" boolean not null default false,
    add column if not exists "headColorHex" text not null default '#FFCC80',
    add column if not exists "torsoColorHex" text not null default '#1E88E5',
    add column if not exists "leftArmColorHex" text not null default '#FFCC80',
    add column if not exists "rightArmColorHex" text not null default '#FFCC80',
    add column if not exists "leftLegColorHex" text not null default '#1E88E5',
    add column if not exists "rightLegColorHex" text not null default '#1E88E5',
    add column if not exists "equippedHeadPartId" text not null default '',
    add column if not exists "equippedTorsoPartId" text not null default '',
    add column if not exists "equippedLeftArmPartId" text not null default '',
    add column if not exists "equippedRightArmPartId" text not null default '',
    add column if not exists "equippedLeftLegPartId" text not null default '',
    add column if not exists "equippedRightLegPartId" text not null default '',
    add column if not exists "equippedHatId" text not null default '',
    add column if not exists "equippedFaceId" text not null default '',
    add column if not exists "equippedShirtId" text not null default '',
    add column if not exists "equippedPantsId" text not null default '',
    add column if not exists "equippedGearId" text not null default '',
    add column if not exists invincible boolean not null default false,
    add column if not exists "friendIds" text[] not null default array[]::text[],
    add column if not exists "likedGameIds" text[] not null default array[]::text[],
    add column if not exists "dislikedGameIds" text[] not null default array[]::text[],
    add column if not exists "blockedUserIds" text[] not null default array[]::text[],
    add column if not exists "streakCount" integer not null default 0,
    add column if not exists "streakLastDate" bigint not null default 0,
    add column if not exists "lastUsernameChange" bigint not null default 0,
    add column if not exists "lastNicknameChange" bigint not null default 0,
    add column if not exists "subscriptionEndDate" bigint not null default 0,
    add column if not exists "lastBloxysResetMonth" text not null default '',
    add column if not exists "lastDailyLogin" bigint not null default 0,
    add column if not exists "loginDayCount" integer not null default 0,
    add column if not exists "unlockedGameIds" text[] not null default array[]::text[],
    add column if not exists "gameTickets" jsonb not null default '{}'::jsonb;

alter table public.users alter column id set not null;
create unique index if not exists users_username_unique_idx on public.users (lower(username));

do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conname = 'users_id_auth_users_fkey'
          and conrelid = 'public.users'::regclass
    ) then
        alter table public.users
            add constraint users_id_auth_users_fkey
            foreign key (id) references auth.users(id) on delete cascade;
    end if;
end $$;

create or replace function public.bloxenix_create_profile_for_auth_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    profile_username text;
    created_millis bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    profile_username := lower(coalesce(
        nullif(new.raw_user_meta_data ->> 'username', ''),
        case when coalesce((new.raw_user_meta_data ->> 'is_guest')::boolean, false)
             then 'guest_' || left(replace(new.id::text, '-', ''), 8)
             else 'user_' || left(replace(new.id::text, '-', ''), 8)
        end
    ));

    insert into public.users (
        id, username, nickname, email, "birthDate", "createdAt",
        "lastActiveAt", "isGuest", "spinPasses", "recentGameIds"
    ) values (
        new.id,
        profile_username,
        coalesce(new.raw_user_meta_data ->> 'username', profile_username),
        new.email,
        coalesce(nullif(new.raw_user_meta_data ->> 'birth_date', '')::bigint, 0),
        created_millis,
        created_millis,
        coalesce((new.raw_user_meta_data ->> 'is_guest')::boolean, false),
        10,
        array[]::text[]
    )
    on conflict (id) do update set email = excluded.email;

    return new;
end;
$$;

drop trigger if exists bloxenix_auth_user_created on auth.users;
create trigger bloxenix_auth_user_created
after insert on auth.users
for each row execute function public.bloxenix_create_profile_for_auth_user();

create or replace function public.bloxenix_protect_profile_privileges()
returns trigger
language plpgsql
set search_path = public
as $$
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
    end if;
    return new;
end;
$$;

drop trigger if exists bloxenix_protect_profile_privileges_trigger on public.users;
create trigger bloxenix_protect_profile_privileges_trigger
before update on public.users
for each row execute function public.bloxenix_protect_profile_privileges();

alter table public.users enable row level security;
drop policy if exists "Users can read own profile" on public.users;
create policy "Users can read own profile"
    on public.users for select to authenticated
    using (auth.uid() = id);

drop policy if exists "Users can update own profile" on public.users;
create policy "Users can update own profile"
    on public.users for update to authenticated
    using (auth.uid() = id)
    with check (auth.uid() = id);

grant select, update on public.users to authenticated;
revoke insert, delete on public.users from anon, authenticated;


-- Public profile projection: never expose email, balances, private social lists,
-- subscription data, or other account/security fields to other users.
create or replace view public.public_profiles
with (security_barrier = true)
as
select
    id,
    username,
    nickname,
    "avatarUrl",
    verified,
    "isAdmin",
    "isModerator",
    "isPrivateAccount",
    "isGuest",
    experience,
    "createdAt",
    "avatarColorHex",
    "skinColorHex",
    "headColorHex",
    "torsoColorHex",
    "leftArmColorHex",
    "rightArmColorHex",
    "leftLegColorHex",
    "rightLegColorHex",
    "interfaceLanguage",
    "gameLanguage",
    region
from public.users
where coalesce("isPrivateAccount", false) = false
   or id = auth.uid();

grant select on public.public_profiles to anon, authenticated;
