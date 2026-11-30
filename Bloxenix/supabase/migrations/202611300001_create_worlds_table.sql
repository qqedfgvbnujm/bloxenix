-- Core Studio world storage.
-- The Android client reads/writes this table through Supabase PostgREST.
create table if not exists public.worlds (
    id text primary key,
    name text not null default 'Untitled Game',
    "iconUrl" text not null default '',
    "previewUrl" text not null default '',
    "authorId" uuid not null references public.users(id) on delete cascade,
    "groupId" text,
    published boolean not null default false,
    "isPrivate" boolean not null default true,
    visits bigint not null default 0,
    "ratingSum" double precision not null default 0,
    "ratingCount" bigint not null default 0,
    likes bigint not null default 0,
    dislikes bigint not null default 0,
    version text not null default '1.0',
    "allowDownload" boolean not null default false,
    "maxPlayersPerServer" integer not null default 100,
    "hasServerLimit" boolean not null default false,
    "maxServers" integer not null default 1000,
    "privateServerPrice" bigint not null default 0,
    "ableToJoin" boolean not null default true,
    "ageCategory" text not null default 'Teens (10-18)',
    "isExclusiveCategory" boolean not null default false,
    "createdAt" bigint not null default ((extract(epoch from now()) * 1000)::bigint),
    "updatedAt" bigint not null default ((extract(epoch from now()) * 1000)::bigint),
    "creationType" text not null default 'GAME',
    "targetBodyPart" text not null default 'Head',
    "priceBloxys" numeric not null default 0,
    "isUgc" boolean not null default false,
    "isLimited" boolean not null default false,
    "maxCopies" integer not null default 100,
    "soldCopies" integer not null default 0,
    "hasTimeLimit" boolean not null default false,
    "timeLimitEndMs" bigint not null default 0,
    "emoteDurationTicks" integer not null default 200,
    "payToJoin" boolean not null default false,
    "payToJoinPrice" numeric not null default 0,
    "allowJoiningWithTickets" boolean not null default false,
    "payForTickets" boolean not null default false,
    "ticketPriceBloxys" numeric not null default 0,
    "autoGiveTicketsPaid" boolean not null default false,
    "autoGiveTicketsPaidFrequency" text not null default 'Give hourly',
    "autoGiveTicketsPaidAmount" integer not null default 1,
    "autoGiveTicketsUsers" boolean not null default false,
    "autoGiveTicketsUsersFrequency" text not null default 'Give hourly',
    "autoGiveTicketsUsersAmount" integer not null default 1,
    "worldJson" text not null default '{}'
);

create index if not exists worlds_author_created_idx on public.worlds ("authorId", "createdAt" desc);
create index if not exists worlds_published_created_idx on public.worlds (published, "createdAt" desc);
create index if not exists worlds_group_created_idx on public.worlds ("groupId", "createdAt" desc) where "groupId" is not null;

alter table public.worlds enable row level security;
revoke all on public.worlds from anon, authenticated;
grant select, insert, update, delete on public.worlds to authenticated;

drop policy if exists "Worlds are visible to owners and catalog users" on public.worlds;
create policy "Worlds are visible to owners and catalog users" on public.worlds for select to authenticated using (published = true or "authorId" = auth.uid());

drop policy if exists "Creators can create their own worlds" on public.worlds;
create policy "Creators can create their own worlds" on public.worlds for insert to authenticated with check ("authorId" = auth.uid());

drop policy if exists "Creators can update their own worlds" on public.worlds;
create policy "Creators can update their own worlds" on public.worlds for update to authenticated using ("authorId" = auth.uid()) with check ("authorId" = auth.uid());

drop policy if exists "Creators can delete their own worlds" on public.worlds;
create policy "Creators can delete their own worlds" on public.worlds for delete to authenticated using ("authorId" = auth.uid());
