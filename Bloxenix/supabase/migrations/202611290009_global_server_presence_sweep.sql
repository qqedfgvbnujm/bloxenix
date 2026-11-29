-- Sweep abandoned servers even when every connected client disappears.
-- The client-side cleanup RPC remains useful for fast reconciliation while a
-- server is active; this scheduled sweep handles the all-clients-gone case.

create or replace function public.bloxenix_sweep_stale_servers()
returns integer
language plpgsql
security definer
set search_path = public, pg_temp
as $bloxenix$
declare
    cutoff_ms bigint := (extract(epoch from now()) * 1000)::bigint - 20000;
    server_row record;
    active_ids text[];
    active_count integer;
    processed_count integer := 0;
begin
    -- Lock each server row so this sweep cannot race join/leave/position RPCs.
    for server_row in
        select s.id
        from public.servers s
        order by s."createdAt"
        for update skip locked
    loop
        delete from public.player_positions
        where server_id = server_row.id
          and last_updated_at < cutoff_ms;

        select coalesce(array_agg(p.user_id::text), '{}')
        into active_ids
        from public.player_positions p
        where p.server_id = server_row.id
          and p.last_updated_at >= cutoff_ms;

        active_count := coalesce(cardinality(active_ids), 0);

        if active_count = 0 then
            delete from public.player_positions
            where server_id = server_row.id;
            delete from public.servers
            where id = server_row.id;
        else
            update public.servers
            set "playerIds" = active_ids,
                "currentPlayers" = active_count
            where id = server_row.id;
        end if;

        processed_count := processed_count + 1;
    end loop;

    return processed_count;
end;
$bloxenix$;

revoke all on function public.bloxenix_sweep_stale_servers() from public, anon, authenticated;
grant execute on function public.bloxenix_sweep_stale_servers() to postgres;

-- Supabase hosts pg_cron; install it in the documented schema and let the
-- postgres role own the scheduled maintenance job.
create extension if not exists pg_cron with schema pg_catalog;
grant usage on schema cron to postgres;
grant all privileges on all tables in schema cron to postgres;

select cron.schedule(
    'bloxenix-server-presence-sweep',
    '* * * * *',
    'select public.bloxenix_sweep_stale_servers();'
);
