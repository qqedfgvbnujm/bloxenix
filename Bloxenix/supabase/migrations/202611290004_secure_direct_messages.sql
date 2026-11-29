-- Private direct messages are stored separately from public server chat.
create table if not exists public.direct_messages (
    id uuid primary key default gen_random_uuid(),
    "senderId" uuid not null references public.users(id) on delete cascade,
    "recipientId" uuid not null references public.users(id) on delete cascade,
    "senderNickname" text not null default '',
    text text not null,
    timestamp bigint not null default ((extract(epoch from now()) * 1000)::bigint),
    "chatKey" text not null,
    constraint direct_messages_not_self check ("senderId" <> "recipientId"),
    constraint direct_messages_text_length check (char_length(text) between 1 and 2000)
);

create index if not exists direct_messages_chat_timestamp_idx
    on public.direct_messages ("chatKey", timestamp asc);

alter table public.direct_messages enable row level security;

drop policy if exists "Direct message participants can read" on public.direct_messages;
create policy "Direct message participants can read"
    on public.direct_messages for select to authenticated
    using (auth.uid() = "senderId" or auth.uid() = "recipientId");

revoke all on public.direct_messages from anon, authenticated;
grant select on public.direct_messages to authenticated;

create or replace function public.bloxenix_send_direct_message(
    target_user_id uuid,
    message_text text
)
returns uuid
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    caller_id uuid := auth.uid();
    clean_text text := btrim(coalesce(message_text, ''));
    caller_nickname text;
    chat_id text;
    message_id uuid;
begin
    if caller_id is null then
        raise exception 'Authentication required';
    end if;
    if target_user_id is null or target_user_id = caller_id then
        raise exception 'Invalid message recipient';
    end if;
    if char_length(clean_text) < 1 or char_length(clean_text) > 2000 then
        raise exception 'Message must contain 1 to 2000 characters';
    end if;

    if not exists (
        select 1 from public.users
        where id = caller_id
          and target_user_id::text = any("friendIds")
    ) or not exists (
        select 1 from public.users
        where id = target_user_id
          and caller_id::text = any("friendIds")
    ) then
        raise exception 'You can only message an accepted friend';
    end if;

    if exists (
        select 1 from public.users
        where id = caller_id
          and target_user_id::text = any("blockedUserIds")
    ) or exists (
        select 1 from public.users
        where id = target_user_id
          and caller_id::text = any("blockedUserIds")
    ) then
        raise exception 'Messages are unavailable for this user';
    end if;

    select coalesce(nickname, username, 'Player')
      into caller_nickname
      from public.users
      where id = caller_id;

    chat_id := case
        when caller_id::text < target_user_id::text
            then caller_id::text || '_' || target_user_id::text
        else target_user_id::text || '_' || caller_id::text
    end;

    insert into public.direct_messages (
        "senderId", "recipientId", "senderNickname", text, timestamp, "chatKey"
    ) values (
        caller_id,
        target_user_id,
        caller_nickname,
        clean_text,
        (extract(epoch from now()) * 1000)::bigint,
        chat_id
    )
    returning id into message_id;

    return message_id;
end;
$$;

revoke all on function public.bloxenix_send_direct_message(uuid, text) from public;
grant execute on function public.bloxenix_send_direct_message(uuid, text) to authenticated;
