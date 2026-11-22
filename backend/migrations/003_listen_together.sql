-- Listen Together rooms. Apply in the Supabase SQL Editor after social.sql.
-- Rooms are scoped to anonymous authenticated users and are never exposed by REST tables.
create schema if not exists social_private;

create table if not exists social_private.listen_rooms (
  room_code text primary key check (room_code ~ '^[A-F0-9]{6}$'),
  host_id uuid not null references auth.users(id) on delete cascade,
  track_id text not null default '',
  track_title text not null default '',
  track_artist text not null default '',
  position_ms bigint not null default 0 check (position_ms >= 0),
  playing boolean not null default false,
  updated_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '4' hour)
);

create table if not exists social_private.listen_room_members (
  room_code text not null references social_private.listen_rooms(room_code) on delete cascade,
  owner uuid not null references auth.users(id) on delete cascade,
  name text not null check (char_length(name) between 2 and 32),
  joined_at timestamptz not null default now(),
  last_seen timestamptz not null default now(),
  primary key (room_code, owner)
);

alter table social_private.listen_rooms enable row level security;
alter table social_private.listen_room_members enable row level security;
revoke all on social_private.listen_rooms from public;
revoke all on social_private.listen_rooms from anon;
revoke all on social_private.listen_rooms from authenticated;
revoke all on social_private.listen_room_members from public;
revoke all on social_private.listen_room_members from anon;
revoke all on social_private.listen_room_members from authenticated;

create or replace function public.listen_room_create(username text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare code text;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if username is null or char_length(trim(username)) not between 2 and 32 then
    raise exception using message = 'LISTEN_NAME_INVALID', errcode = 'P0001';
  end if;
  delete from social_private.listen_rooms where expires_at <= now();
  loop
    code := upper(substr(md5(random()::text || clock_timestamp()::text), 1, 6));
    exit when not exists(select 1 from social_private.listen_rooms where room_code = code);
  end loop;
  insert into social_private.listen_rooms(room_code, host_id) values(code, auth.uid());
  insert into social_private.listen_room_members(room_code, owner, name) values(code, auth.uid(), trim(username));
  return jsonb_build_object('room_code', code);
end $$;

create or replace function public.listen_room_join(username text, room_code text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare room social_private.listen_rooms;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if username is null or char_length(trim(username)) not between 2 and 32 then
    raise exception using message = 'LISTEN_NAME_INVALID', errcode = 'P0001';
  end if;
  select * into room from social_private.listen_rooms
    where social_private.listen_rooms.room_code = upper(trim(listen_room_join.room_code))
      and expires_at > now()
    for update;
  if room.room_code is null then raise exception using message = 'LISTEN_ROOM_NOT_FOUND', errcode = 'P0001'; end if;
  delete from social_private.listen_room_members
    where social_private.listen_room_members.room_code = room.room_code
      and last_seen <= now() - interval '30' second;
  if not exists(select 1 from social_private.listen_room_members where social_private.listen_room_members.room_code = room.room_code and owner = auth.uid())
      and (select count(*) from social_private.listen_room_members where social_private.listen_room_members.room_code = room.room_code) >= 20 then
    raise exception using message = 'LISTEN_ROOM_FULL', errcode = 'P0001';
  end if;
  insert into social_private.listen_room_members(room_code, owner, name)
    values(room.room_code, auth.uid(), trim(username))
    on conflict(room_code, owner) do update set name = excluded.name, last_seen = now();
  update social_private.listen_rooms lr set expires_at = now() + interval '4' hour where lr.room_code = room.room_code;
  return jsonb_build_object('room_code', room.room_code, 'host_id', room.host_id);
end $$;

create or replace function public.listen_room_state(room_code text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare room social_private.listen_rooms; members jsonb;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  select * into room from social_private.listen_rooms
    where social_private.listen_rooms.room_code = upper(trim(listen_room_state.room_code))
      and expires_at > now();
  if room.room_code is null then raise exception using message = 'LISTEN_ROOM_NOT_FOUND', errcode = 'P0001'; end if;
  update social_private.listen_room_members set last_seen = now()
    where social_private.listen_room_members.room_code = room.room_code and owner = auth.uid();
  if not found then raise exception using message = 'LISTEN_ROOM_NOT_MEMBER', errcode = 'P0001'; end if;
  select coalesce(jsonb_agg(jsonb_build_object(
    'id', m.owner, 'name', m.name, 'host', m.owner = room.host_id
  ) order by m.joined_at), '[]'::jsonb) into members
  from social_private.listen_room_members m
  where m.room_code = room.room_code and m.last_seen > now() - interval '30' second;
  return jsonb_build_object(
    'room_code', room.room_code,
    'host_id', room.host_id,
    'track_id', room.track_id,
    'track_title', room.track_title,
    'track_artist', room.track_artist,
    'position_ms', room.position_ms,
    'playing', room.playing,
    'updated_at_ms', (extract(epoch from room.updated_at) * 1000)::bigint,
    'members', members
  );
end $$;

create or replace function public.listen_room_publish(
  room_code text, track_id text, track_title text, track_artist text, position_ms bigint, is_playing boolean
)
returns jsonb language plpgsql security definer set search_path = '' as $$
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  update social_private.listen_rooms r set
    track_id = left(coalesce(listen_room_publish.track_id, ''), 128),
    track_title = left(coalesce(listen_room_publish.track_title, ''), 256),
    track_artist = left(coalesce(listen_room_publish.track_artist, ''), 256),
    position_ms = least(greatest(coalesce(listen_room_publish.position_ms, 0), 0), 86400000),
    playing = coalesce(listen_room_publish.is_playing, false),
    updated_at = now(), expires_at = now() + interval '4' hour
  where r.room_code = upper(trim(listen_room_publish.room_code))
    and r.host_id = auth.uid() and r.expires_at > now();
  if not found then raise exception using message = 'LISTEN_ROOM_NOT_HOST', errcode = 'P0001'; end if;
  return '{}'::jsonb;
end $$;

create or replace function public.listen_room_leave(room_code text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare room social_private.listen_rooms;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  select * into room from social_private.listen_rooms
    where social_private.listen_rooms.room_code = upper(trim(listen_room_leave.room_code));
  if room.room_code is null then return '{}'::jsonb; end if;
  if room.host_id = auth.uid() then
    delete from social_private.listen_rooms where social_private.listen_rooms.room_code = room.room_code;
  else
    delete from social_private.listen_room_members
      where social_private.listen_room_members.room_code = room.room_code and owner = auth.uid();
    if not found then raise exception using message = 'LISTEN_ROOM_NOT_MEMBER', errcode = 'P0001'; end if;
  end if;
  return '{}'::jsonb;
end $$;

revoke all on function public.listen_room_create(text) from public;
revoke all on function public.listen_room_create(text) from anon;
revoke all on function public.listen_room_join(text, text) from public;
revoke all on function public.listen_room_join(text, text) from anon;
revoke all on function public.listen_room_state(text) from public;
revoke all on function public.listen_room_state(text) from anon;
revoke all on function public.listen_room_publish(text, text, text, text, bigint, boolean) from public;
revoke all on function public.listen_room_publish(text, text, text, text, bigint, boolean) from anon;
revoke all on function public.listen_room_leave(text) from public;
revoke all on function public.listen_room_leave(text) from anon;
grant execute on function public.listen_room_create(text) to authenticated;
grant execute on function public.listen_room_join(text, text) to authenticated;
grant execute on function public.listen_room_state(text) to authenticated;
grant execute on function public.listen_room_publish(text, text, text, text, bigint, boolean) to authenticated;
grant execute on function public.listen_room_leave(text) to authenticated;
