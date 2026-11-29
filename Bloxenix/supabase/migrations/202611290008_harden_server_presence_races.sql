-- Keep server membership and heartbeat rows consistent under concurrent requests.
-- New members receive an initial heartbeat so cleanup cannot remove them before
-- their first position update reaches PostgREST.

create or replace function public.bloxenix_join_server(target_server_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $bloxenix$
declare
    caller_id uuid := auth.uid();
    server_row public.servers%rowtype;
    caller_friends text[];
    owner_friends text[];
    now_ms bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    if caller_id is null then raise exception 'Authentication required'; end if;

    select * into server_row
    from public.servers
    where id = target_server_id
    for update;
    if not found then raise exception 'Server not found'; end if;

    if server_row."isPrivate" and server_row."ownerId" <> caller_id
       and not (caller_id::text = any(server_row."playerIds")) then
        select coalesce("friendIds", '{}') into caller_friends
        from public.users where id = caller_id;
        select coalesce("friendIds", '{}') into owner_friends
        from public.users where id = server_row."ownerId";

        if server_row."privacyMode" = 'only_me' then
            raise exception 'This server is private';
        elsif server_row."privacyMode" = 'friends'
          and not (caller_id::text = any(owner_friends)) then
            raise exception 'This server is for friends only';
        elsif server_row."privacyMode" = 'friends_of_friends'
          and not (coalesce(caller_friends, '{}') && coalesce(owner_friends, '{}')) then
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

    insert into public.player_positions (
        server_id, user_id, x, y, z, yaw, last_updated_at
    ) values (
        target_server_id, caller_id, 0, 0, 0, 0, now_ms
    )
    on conflict (server_id, user_id) do update
    set last_updated_at = excluded.last_updated_at;

    return jsonb_build_object(
        'id', server_row.id,
        'gameId', server_row."gameId",
        'currentPlayers', server_row."currentPlayers",
        'maxPlayers', server_row."maxPlayers"
    );
end;
$bloxenix$;

create or replace function public.bloxenix_update_server_position(
    target_server_id uuid,
    position_x double precision,
    position_y double precision,
    position_z double precision,
    position_yaw double precision
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $bloxenix$
declare
    caller_id uuid := auth.uid();
begin
    if caller_id is null then raise exception 'Authentication required'; end if;
    if position_x is null or position_y is null or position_z is null or position_yaw is null then
        raise exception 'Position values are required';
    end if;
    if abs(position_x) > 1000000 or abs(position_y) > 1000000
       or abs(position_z) > 1000000 or abs(position_yaw) > 360000 then
        raise exception 'Position values are outside allowed bounds';
    end if;

    -- Serialize position writes with join/leave/presence-cleanup transactions.
    perform 1
    from public.servers s
    where s.id = target_server_id
      and caller_id::text = any(s."playerIds")
    for update;
    if not found then
        raise exception 'Player is not a member of this server';
    end if;

    insert into public.player_positions (
        server_id, user_id, x, y, z, yaw, last_updated_at
    ) values (
        target_server_id, caller_id, position_x, position_y, position_z,
        position_yaw, (extract(epoch from now()) * 1000)::bigint
    )
    on conflict (server_id, user_id) do update
    set x = excluded.x,
        y = excluded.y,
        z = excluded.z,
        yaw = excluded.yaw,
        last_updated_at = excluded.last_updated_at;
end;
$bloxenix$;

create or replace function public.bloxenix_leave_server(target_server_id uuid)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $bloxenix$
declare
    caller_id uuid := auth.uid();
    remaining_player_ids text[];
    did_leave boolean := false;
begin
    if caller_id is null then raise exception 'Authentication required'; end if;

    update public.servers
    set "playerIds" = array_remove("playerIds", caller_id::text),
        "currentPlayers" = greatest(0, "currentPlayers" - 1)
    where id = target_server_id
      and caller_id::text = any("playerIds")
    returning "playerIds" into remaining_player_ids;
    did_leave := found;

    delete from public.player_positions
    where server_id = target_server_id and user_id = caller_id;

    -- A server with no members has no owner heartbeat left to trigger cleanup.
    if not did_leave then
        return;
    end if;

    if cardinality(coalesce(remaining_player_ids, '{}')) = 0 then
        delete from public.servers where id = target_server_id;
    end if;
end;
$bloxenix$;

revoke all on function public.bloxenix_join_server(uuid) from public;
revoke all on function public.bloxenix_update_server_position(uuid, double precision, double precision, double precision, double precision) from public;
revoke all on function public.bloxenix_leave_server(uuid) from public;
grant execute on function public.bloxenix_join_server(uuid) to authenticated;
grant execute on function public.bloxenix_update_server_position(uuid, double precision, double precision, double precision, double precision) to authenticated;
grant execute on function public.bloxenix_leave_server(uuid) to authenticated;
