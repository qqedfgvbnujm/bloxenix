-- Secure friend requests and atomic friendship acceptance.
-- Apply after the profile/auth foundation migration.

create table if not exists public.friend_requests (
    id uuid primary key default gen_random_uuid(),
    "fromUserId" uuid not null references public.users(id) on delete cascade,
    "toUserId" uuid not null references public.users(id) on delete cascade,
    "createdAt" bigint not null default ((extract(epoch from now()) * 1000)::bigint),
    "hiddenFromTarget" boolean not null default false,
    constraint friend_requests_not_self check ("fromUserId" <> "toUserId")
);

create index if not exists friend_requests_target_created_idx
    on public.friend_requests ("toUserId", "createdAt" desc);
create index if not exists friend_requests_sender_created_idx
    on public.friend_requests ("fromUserId", "createdAt" desc);

alter table public.friend_requests enable row level security;
drop policy if exists "Participants can read visible friend requests" on public.friend_requests;
create policy "Participants can read visible friend requests"
    on public.friend_requests for select to authenticated
    using (
        "fromUserId" = auth.uid()
        or ("toUserId" = auth.uid() and not "hiddenFromTarget")
    );

drop policy if exists "Participants can delete friend requests" on public.friend_requests;
create policy "Participants can delete friend requests"
    on public.friend_requests for delete to authenticated
    using ("fromUserId" = auth.uid() or "toUserId" = auth.uid());

revoke insert, update on public.friend_requests from anon, authenticated;
grant select, delete on public.friend_requests to authenticated;

create or replace function public.bloxenix_send_friend_request(target_user_id uuid)
returns uuid
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    caller_id uuid := auth.uid();
    request_id uuid;
    target_blocked boolean;
begin
    if caller_id is null then
        raise exception 'Authentication required';
    end if;
    if target_user_id is null or target_user_id = caller_id then
        raise exception 'Invalid friend request target';
    end if;

    select coalesce(caller_id::text = any("blockedUserIds"), false)
      into target_blocked
      from public.users
      where id = target_user_id;

    if not found then
        raise exception 'Target user not found';
    end if;

    if exists (
        select 1 from public.users
        where id = caller_id
          and target_user_id::text = any("blockedUserIds")
    ) then
        raise exception 'This user is blocked';
    end if;

    if exists (
        select 1 from public.friend_requests
        where "fromUserId" = caller_id and "toUserId" = target_user_id
    ) then
        raise exception 'Friend request already sent';
    end if;

    if exists (
        select 1 from public.users
        where id = caller_id and target_user_id::text = any("friendIds")
    ) then
        raise exception 'Users are already friends';
    end if;

    insert into public.friend_requests ("fromUserId", "toUserId", "createdAt", "hiddenFromTarget")
    values (
        caller_id,
        target_user_id,
        (extract(epoch from now()) * 1000)::bigint,
        target_blocked
    )
    returning id into request_id;

    return request_id;
end;
$$;

-- Keep friendIds server-managed; clients cannot forge friendships by editing their profile.
create or replace function public.bloxenix_protect_friend_ids()
returns trigger
language plpgsql
set search_path = public, pg_temp
as $
begin
    if auth.uid() = old.id
       and current_setting('bloxenix.social_update', true) is distinct from 'true' then
        new."friendIds" := old."friendIds";
    end if;
    return new;
end;
$;

drop trigger if exists bloxenix_protect_friend_ids_trigger on public.users;
create trigger bloxenix_protect_friend_ids_trigger
before update on public.users
for each row execute function public.bloxenix_protect_friend_ids();

create or replace function public.bloxenix_accept_friend_request(request_id uuid)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    caller_id uuid := auth.uid();
    sender_id uuid;
    recipient_id uuid;
begin
    if caller_id is null then
        raise exception 'Authentication required';
    end if;

    select "fromUserId", "toUserId"
      into sender_id, recipient_id
      from public.friend_requests
      where id = request_id
        and "toUserId" = caller_id
        and not "hiddenFromTarget"
      for update;

    if not found then
        raise exception 'Friend request not found or unavailable';
    end if;

    if exists (
        select 1 from public.users
        where id = sender_id and caller_id::text = any("blockedUserIds")
    ) or exists (
        select 1 from public.users
        where id = recipient_id and sender_id::text = any("blockedUserIds")
    ) then
        raise exception 'Friend request is no longer available';
    end if;

    perform set_config('bloxenix.social_update', 'true', true);

    update public.users
       set "friendIds" = case
           when recipient_id::text = any("friendIds") then "friendIds"
           else array_append("friendIds", recipient_id::text)
       end
     where id = sender_id;

    update public.users
       set "friendIds" = case
           when sender_id::text = any("friendIds") then "friendIds"
           else array_append("friendIds", sender_id::text)
       end
     where id = recipient_id;

    delete from public.friend_requests where id = request_id;
end;
$$;

revoke all on function public.bloxenix_send_friend_request(uuid) from public;
revoke all on function public.bloxenix_accept_friend_request(uuid) from public;
grant execute on function public.bloxenix_send_friend_request(uuid) to authenticated;
grant execute on function public.bloxenix_accept_friend_request(uuid) to authenticated;
