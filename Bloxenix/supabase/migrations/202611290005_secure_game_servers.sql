-- Server lifecycle is managed atomically by the database.
create table if not exists public.servers (
    id uuid primary key default gen_random_uuid(),
    "gameId" text not null,
    "ownerId" uuid not null references public.users(id) on delete cascade,
    "isPrivate" boolean not null default false,
    "privacyMode" text not null default 'friends',
    "currentPlayers" integer not null default 0,
    "maxPlayers" integer not null default 100,
    "createdAt" bigint not null default ((extract(epoch from now()) * 1000)::bigint),
    "playerIds" text[] not null default '{}',
    constraint servers_privacy_mode_check check ("privacyMode" in ('friends', 'friends_of_friends', 'only_me')),
    constraint servers_player_capacity_check check ("maxPlayers" between 1 and 100 and "currentPlayers" between 0 and "maxPlayers")
);

create index if not exists servers_game_created_idx
    on public.servers ("gameId", "createdAt" desc);

alter table public.servers enable row level security;
revoke all on public.servers from anon, authenticated;
grant select on public.servers to authenticated;

create or replace function public.bloxenix_can_access_private_server(
    server_owner_id uuid,
    server_privacy_mode text,
    server_player_ids text[]
)
returns boolean
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $bloxenix$
declare
    caller_id uuid := auth.uid();
    caller_friends text[];
    owner_friends text[];
begin
    if caller_id is null then return false; end if;
    if caller_id = server_owner_id then return true; end if;
    if caller_id::text = any(coalesce(server_player_ids, '{}')) then return true; end if;
    if server_privacy_mode = 'only_me' then return false; end if;

    select coalesce("friendIds", '{}') into caller_friends
    from public.users where id = caller_id;
    select coalesce("friendIds", '{}') into owner_friends
    from public.users where id = server_owner_id;

    if server_privacy_mode = 'friends' then
        return caller_id::text = any(owner_friends);
    elsif server_privacy_mode = 'friends_of_friends' then
        return coalesce(caller_friends, '{}') && coalesce(owner_friends, '{}');
    end if;
    return false;
end;
$bloxenix$;

revoke all on function public.bloxenix_can_access_private_server(uuid, text, text[]) from public;
grant execute on function public.bloxenix_can_access_private_server(uuid, text, text[]) to authenticated;

drop policy if exists "Players can view accessible servers" on public.servers;
create policy "Players can view accessible servers"
on public.servers for select to authenticated
using (
    not "isPrivate"
    or public.bloxenix_can_access_private_server("ownerId", "privacyMode", "playerIds")
);

create or replace function public.bloxenix_create_server(
    target_game_id text,
    make_private boolean,
    selected_privacy_mode text,
    player_limit integer
)
returns uuid
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    caller_id uuid := auth.uid();
    created_server_id uuid;
begin
    if caller_id is null then raise exception 'Authentication required'; end if;
    if target_game_id is null or btrim(target_game_id) = '' then raise exception 'Invalid game'; end if;
    if player_limit is null or player_limit < 1 or player_limit > 100 then raise exception 'Player limit must be between 1 and 100'; end if;
    if selected_privacy_mode not in ('friends', 'friends_of_friends', 'only_me') then
        raise exception 'Invalid privacy mode';
    end if;

    insert into public.servers (
        "gameId", "ownerId", "isPrivate", "privacyMode",
        "currentPlayers", "maxPlayers", "createdAt", "playerIds"
    ) values (
        target_game_id, caller_id, coalesce(make_private, false), selected_privacy_mode,
        1, player_limit, (extract(epoch from now()) * 1000)::bigint, array[caller_id::text]
    )
    returning id into created_server_id;

    return created_server_id;
end;
$$;

create or replace function public.bloxenix_join_server(target_server_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    caller_id uuid := auth.uid();
    server_row public.servers%rowtype;
    caller_friends text[];
    owner_friends text[];
begin
    if caller_id is null then raise exception 'Authentication required'; end if;
    select * into server_row from public.servers where id = target_server_id for update;
    if not found then raise exception 'Server not found'; end if;

    if server_row."isPrivate" and server_row."ownerId" <> caller_id
       and not (caller_id::text = any(server_row."playerIds")) then
        select coalesce("friendIds", '{}') into caller_friends from public.users where id = caller_id;
        select coalesce("friendIds", '{}') into owner_friends from public.users where id = server_row."ownerId";
        if server_row."privacyMode" = 'only_me' then
            raise exception 'This server is private';
        elsif server_row."privacyMode" = 'friends'
          and not (caller_id::text = any(owner_friends)) then
            raise exception 'This server is for friends only';
        elsif server_row."privacyMode" = 'friends_of_friends'
          and not (caller_friends && owner_friends) then
            raise exception 'This server is for friends of friends';
        end if;
    end if;

    if not (caller_id::text = any(server_row."playerIds")) then
        if server_row."currentPlayers" >= server_row."maxPlayers" then
            raise exception 'Server is full';
        end if;
        update public.servers
        set "playerIds" = array_append("playerIds", caller_id::text),
            "currentPlayers" = "currentPlayers" + 1
        where id = target_server_id
        returning * into server_row;
    end if;

    return jsonb_build_object(
        'id', server_row.id,
        'gameId', server_row."gameId",
        'currentPlayers', server_row."currentPlayers",
        'maxPlayers', server_row."maxPlayers"
    );
end;
$$;

create or replace function public.bloxenix_leave_server(target_server_id uuid)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    caller_id uuid := auth.uid();
begin
    if caller_id is null then raise exception 'Authentication required'; end if;
    update public.servers
    set "playerIds" = array_remove("playerIds", caller_id::text),
        "currentPlayers" = greatest(0, "currentPlayers" - 1)
    where id = target_server_id
      and caller_id::text = any("playerIds");
end;
$$;

create or replace function public.bloxenix_shutdown_server(target_server_id uuid)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    caller_id uuid := auth.uid();
begin
    if caller_id is null then raise exception 'Authentication required'; end if;
    delete from public.servers
    where id = target_server_id and "ownerId" = caller_id;
    if not found then raise exception 'Only the server owner can shut down this server'; end if;
end;
$$;

revoke all on function public.bloxenix_create_server(text, boolean, text, integer) from public;
revoke all on function public.bloxenix_join_server(uuid) from public;
revoke all on function public.bloxenix_leave_server(uuid) from public;
revoke all on function public.bloxenix_shutdown_server(uuid) from public;
grant execute on function public.bloxenix_create_server(text, boolean, text, integer) to authenticated;
grant execute on function public.bloxenix_join_server(uuid) to authenticated;
grant execute on function public.bloxenix_leave_server(uuid) to authenticated;
grant execute on function public.bloxenix_shutdown_server(uuid) to authenticated;
