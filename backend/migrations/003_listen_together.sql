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

-- Bersihkan fungsi lama di public jika ada overload ambigu sebelumnya
do $$
declare
  func_record record;
begin
  for func_record in (
    select p.oid::regprocedure as func_signature
    from pg_proc p
    join pg_namespace n on p.pronamespace = n.oid
    where n.nspname = 'public' and p.proname like 'listen_room_%'
  ) loop
    execute 'drop function if exists ' || func_record.func_signature || ' cascade';
  end loop;
end $$;

create or replace function public.listen_room_create(username text)
returns jsonb language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
  v_code text;
  v_user_id uuid := auth.uid();
  v_clean_name text := trim(username);
begin
  if v_user_id is null then raise exception 'Authentication required'; end if;
  if v_clean_name is null or char_length(v_clean_name) not between 2 and 32 then
    raise exception using message = 'LISTEN_NAME_INVALID', errcode = 'P0001';
  end if;
  delete from social_private.listen_rooms lr where lr.expires_at <= now();
  loop
    v_code := upper(substr(md5(random()::text || clock_timestamp()::text), 1, 6));
    exit when not exists(select 1 from social_private.listen_rooms lr where lr.room_code = v_code);
  end loop;
  insert into social_private.listen_rooms(room_code, host_id) values(v_code, v_user_id);
  insert into social_private.listen_room_members(room_code, owner, name) values(v_code, v_user_id, v_clean_name);
  return jsonb_build_object('room_code', v_code);
end $$;

create or replace function public.listen_room_join(username text, room_code text)
returns jsonb language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
  v_user_id uuid := auth.uid();
  v_clean_code text := upper(trim(room_code));
  v_clean_name text := trim(username);
  v_host_id uuid;
begin
  if v_user_id is null then raise exception 'Authentication required'; end if;
  if v_clean_name is null or char_length(v_clean_name) not between 2 and 32 then
    raise exception using message = 'LISTEN_NAME_INVALID', errcode = 'P0001';
  end if;
  select lr.host_id into v_host_id from social_private.listen_rooms lr
    where lr.room_code = v_clean_code
      and lr.expires_at > now()
    for update;
  if v_host_id is null then raise exception using message = 'LISTEN_ROOM_NOT_FOUND', errcode = 'P0001'; end if;
  delete from social_private.listen_room_members m
    where m.room_code = v_clean_code
      and m.last_seen <= now() - interval '30' second;
  if not exists(select 1 from social_private.listen_room_members m where m.room_code = v_clean_code and m.owner = v_user_id)
      and (select count(*) from social_private.listen_room_members m where m.room_code = v_clean_code) >= 20 then
    raise exception using message = 'LISTEN_ROOM_FULL', errcode = 'P0001';
  end if;
  insert into social_private.listen_room_members(room_code, owner, name)
    values(v_clean_code, v_user_id, v_clean_name)
    on conflict(room_code, owner) do update set name = excluded.name, last_seen = now();
  update social_private.listen_rooms lr set expires_at = now() + interval '4' hour where lr.room_code = v_clean_code;
  return jsonb_build_object('room_code', v_clean_code, 'host_id', v_host_id);
end $$;

create or replace function public.listen_room_state(room_code text)
returns jsonb language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
  v_user_id uuid := auth.uid();
  v_clean_code text := upper(trim(room_code));
  v_room record;
  v_members jsonb;
begin
  if v_user_id is null then raise exception 'Authentication required'; end if;
  select lr.room_code, lr.host_id, lr.track_id, lr.track_title, lr.track_artist, lr.position_ms, lr.playing, lr.updated_at
    into v_room
    from social_private.listen_rooms lr
    where lr.room_code = v_clean_code
      and lr.expires_at > now();
  if v_room.room_code is null then raise exception using message = 'LISTEN_ROOM_NOT_FOUND', errcode = 'P0001'; end if;
  update social_private.listen_room_members m set last_seen = now()
    where m.room_code = v_clean_code and m.owner = v_user_id;
  if not found then raise exception using message = 'LISTEN_ROOM_NOT_MEMBER', errcode = 'P0001'; end if;
  select coalesce(jsonb_agg(jsonb_build_object(
    'id', m.owner, 'name', m.name, 'host', m.owner = v_room.host_id
  ) order by m.joined_at), '[]'::jsonb) into v_members
  from social_private.listen_room_members m
  where m.room_code = v_clean_code and m.last_seen > now() - interval '30' second;
  return jsonb_build_object(
    'room_code', v_room.room_code,
    'host_id', v_room.host_id,
    'track_id', v_room.track_id,
    'track_title', v_room.track_title,
    'track_artist', v_room.track_artist,
    'position_ms', v_room.position_ms,
    'playing', v_room.playing,
    'updated_at_ms', (extract(epoch from v_room.updated_at) * 1000)::bigint,
    'members', v_members
  );
end $$;

create or replace function public.listen_room_publish(
  room_code text, track_id text, track_title text, track_artist text, position_ms bigint, is_playing boolean
)
returns jsonb language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
  v_user_id uuid := auth.uid();
  v_clean_code text := upper(trim(room_code));
begin
  if v_user_id is null then raise exception 'Authentication required'; end if;
  update social_private.listen_rooms lr set
    track_id = left(coalesce(listen_room_publish.track_id, ''), 128),
    track_title = left(coalesce(listen_room_publish.track_title, ''), 256),
    track_artist = left(coalesce(listen_room_publish.track_artist, ''), 256),
    position_ms = least(greatest(coalesce(listen_room_publish.position_ms, 0), 0), 86400000),
    playing = coalesce(listen_room_publish.is_playing, false),
    updated_at = now(), expires_at = now() + interval '4' hour
  where lr.room_code = v_clean_code
    and lr.host_id = v_user_id and lr.expires_at > now();
  if not found then raise exception using message = 'LISTEN_ROOM_NOT_HOST', errcode = 'P0001'; end if;
  return '{}'::jsonb;
end $$;

create or replace function public.listen_room_leave(room_code text)
returns jsonb language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
  v_user_id uuid := auth.uid();
  v_clean_code text := upper(trim(room_code));
  v_host_id uuid;
begin
  if v_user_id is null then raise exception 'Authentication required'; end if;
  select lr.host_id into v_host_id from social_private.listen_rooms lr
    where lr.room_code = v_clean_code;
  if v_host_id is null then return '{}'::jsonb; end if;
  if v_host_id = v_user_id then
    delete from social_private.listen_rooms lr where lr.room_code = v_clean_code;
  else
    delete from social_private.listen_room_members m
      where m.room_code = v_clean_code and m.owner = v_user_id;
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
