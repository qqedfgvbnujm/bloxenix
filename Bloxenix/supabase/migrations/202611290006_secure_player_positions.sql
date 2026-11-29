-- Store one authoritative position per player per game server.
create table if not exists public.player_positions (
    server_id uuid not null references public.servers(id) on delete cascade,
    user_id uuid not null references public.users(id) on delete cascade,
    x double precision not null default 0,
    y double precision not null default 0,
    z double precision not null default 0,
    yaw double precision not null default 0,
    last_updated_at bigint not null default ((extract(epoch from now()) * 1000)::bigint),
    primary key (server_id, user_id)
);

create index if not exists player_positions_server_updated_idx
    on public.player_positions (server_id, last_updated_at desc);

alter table public.player_positions enable row level security;
revoke all on public.player_positions from anon, authenticated;
grant select on public.player_positions to authenticated;

drop policy if exists "Server members can read player positions" on public.player_positions;
create policy "Server members can read player positions"
on public.player_positions for select to authenticated
using (
    exists (
        select 1
        from public.servers s
        where s.id = server_id
          and auth.uid()::text = any(s."playerIds")
    )
);

-- Remove the departing player's last position in the same transaction as leaving.
create or replace function public.bloxenix_leave_server(target_server_id uuid)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $bloxenix$
declare
    caller_id uuid := auth.uid();
begin
    if caller_id is null then raise exception 'Authentication required'; end if;

    update public.servers
    set "playerIds" = array_remove("playerIds", caller_id::text),
        "currentPlayers" = greatest(0, "currentPlayers" - 1)
    where id = target_server_id
      and caller_id::text = any("playerIds");

    delete from public.player_positions
    where server_id = target_server_id and user_id = caller_id;
end;
$bloxenix$;

revoke all on function public.bloxenix_leave_server(uuid) from public;
grant execute on function public.bloxenix_leave_server(uuid) to authenticated;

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
as $$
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

    if not exists (
        select 1 from public.servers s
        where s.id = target_server_id
          and caller_id::text = any(s."playerIds")
    ) then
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
$$;

revoke all on function public.bloxenix_update_server_position(uuid, double precision, double precision, double precision, double precision) from public;
grant execute on function public.bloxenix_update_server_position(uuid, double precision, double precision, double precision, double precision) to authenticated;
