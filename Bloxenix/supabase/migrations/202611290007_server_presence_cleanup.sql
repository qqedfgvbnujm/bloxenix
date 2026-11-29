-- Reconcile server membership against recent position heartbeats.
-- A client is considered disconnected after 20 seconds without a position update.
create or replace function public.bloxenix_cleanup_stale_server_players(target_server_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $bloxenix$
declare
    caller_id uuid := auth.uid();
    cutoff_ms bigint := (extract(epoch from now()) * 1000)::bigint - 20000;
    active_ids text[];
    active_count integer;
begin
    if caller_id is null then raise exception 'Authentication required'; end if;

    perform 1
    from public.servers
    where id = target_server_id
      and caller_id::text = any("playerIds")
    for update;
    if not found then raise exception 'Player is not a member of this server'; end if;

    delete from public.player_positions
    where server_id = target_server_id
      and last_updated_at < cutoff_ms;

    select coalesce(array_agg(p.user_id::text), '{}')
    into active_ids
    from public.player_positions p
    where p.server_id = target_server_id
      and p.last_updated_at >= cutoff_ms;

    active_count := coalesce(cardinality(active_ids), 0);

    update public.servers
    set "playerIds" = active_ids,
        "currentPlayers" = active_count
    where id = target_server_id;

    if active_count = 0 then
        delete from public.servers where id = target_server_id;
    end if;

    return jsonb_build_object(
        'serverId', target_server_id,
        'playerIds', active_ids,
        'currentPlayers', active_count
    );
end;
$bloxenix$;

revoke all on function public.bloxenix_cleanup_stale_server_players(uuid) from public;
grant execute on function public.bloxenix_cleanup_stale_server_players(uuid) to authenticated;
