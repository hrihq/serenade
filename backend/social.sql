-- Run once in the Supabase SQL editor. Enable Authentication > Anonymous sign-ins.
create schema if not exists social_private;
revoke all on schema social_private from public;

create table social_private.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  code text unique not null default gen_random_uuid()::text,
  name text not null check (char_length(name) between 2 and 32),
  sharing boolean not null default false,
  seen timestamptz, track_id text not null default '',
  track_title text not null default '', track_artist text not null default ''
);
create table social_private.follows (
  owner uuid references social_private.profiles(id) on delete cascade,
  friend uuid references social_private.profiles(id) on delete cascade,
  primary key(owner, friend), check (owner <> friend)
);
create table social_private.listening (
  owner uuid references social_private.profiles(id) on delete cascade,
  week date not null, ms bigint not null default 0, primary key(owner, week)
);
alter table social_private.profiles enable row level security;
alter table social_private.follows enable row level security;
alter table social_private.listening enable row level security;

create table if not exists social_private.name_claims (
  name_key text primary key,
  owner uuid not null references auth.users(id) on delete cascade
);
alter table social_private.name_claims enable row level security;
revoke all on social_private.name_claims from public, anon, authenticated;
insert into social_private.name_claims(name_key, owner)
select distinct on (lower(trim(name))) lower(trim(name)), id
from social_private.profiles order by lower(trim(name)), id
on conflict (name_key) do nothing;

create or replace function public.social_profile(display_name text, sharing boolean)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
  normalized text := lower(trim(display_name));
  v_old_id uuid;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if display_name is null or char_length(trim(display_name)) not between 2 and 32 then
    raise exception using message = 'SOCIAL_NAME_INVALID', errcode = 'P0001';
  end if;
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(auth.uid()::text, 0));

  if not sharing and exists(select 1 from social_private.profiles where id=auth.uid()) then
    update social_private.profiles set sharing=false, track_id='', track_title='', track_artist='', seen=null where id=auth.uid();
    return '{}'::jsonb;
  end if;

  -- 1. Upsert profile for current user FIRST so foreign keys (listening_owner_fkey, follows) succeed
  insert into social_private.profiles(id, name, sharing, seen)
  values(auth.uid(), trim(display_name), sharing, now())
  on conflict(id) do update set
    name = excluded.name,
    sharing = excluded.sharing,
    seen = now();

  -- 2. Locate any old orphaned profile holding this name
  select id into v_old_id from social_private.profiles
  where id <> auth.uid() and lower(trim(name)) = normalized;

  if v_old_id is null then
    select owner into v_old_id from social_private.name_claims
    where name_key = normalized and owner <> auth.uid();
  end if;

  -- 3. If an old account held this name, merge data safely to auth.uid()
  if v_old_id is not null and v_old_id <> auth.uid() then
    -- Merge listening history
    insert into social_private.listening(owner, week, ms)
    select auth.uid(), week, ms from social_private.listening where owner = v_old_id
    on conflict (owner, week) do update set ms = social_private.listening.ms + excluded.ms;
    delete from social_private.listening where owner = v_old_id;

    -- Merge follows (following)
    insert into social_private.follows(owner, friend)
    select auth.uid(), friend from social_private.follows
    where owner = v_old_id and friend <> auth.uid()
    on conflict do nothing;
    delete from social_private.follows where owner = v_old_id;

    -- Merge follows (followers)
    insert into social_private.follows(owner, friend)
    select owner, auth.uid() from social_private.follows
    where friend = v_old_id and owner <> auth.uid()
    on conflict do nothing;
    delete from social_private.follows where friend = v_old_id;

    -- Delete old claims and profile
    delete from social_private.name_claims where owner = v_old_id;
    delete from social_private.profiles where id = v_old_id;
  end if;

  -- 4. Upsert claim for current user
  insert into social_private.name_claims as claims(name_key, owner)
  values(normalized, auth.uid())
  on conflict(name_key) do update set owner = auth.uid();

  delete from social_private.name_claims where owner = auth.uid() and name_key <> normalized;

  return '{}'::jsonb;
end $$;

create or replace function public.social_follow(friend_code text, remove_friend boolean default false)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare target uuid;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if not exists(select 1 from social_private.profiles where id=auth.uid()) then
    raise exception using message = 'PROFILE_REQUIRED', errcode = 'P0001';
  end if;
  select id into target from social_private.profiles where code=trim(friend_code);
  if target is null or target=auth.uid() then raise exception 'Invalid friend code'; end if;
  if remove_friend then
    delete from social_private.follows where owner=auth.uid() and friend=target;
  else
    if (select count(*) from social_private.follows where owner=auth.uid()) >= 100 then
      raise exception 'Friend limit reached';
    end if;
    insert into social_private.follows(owner, friend) values(auth.uid(),target) on conflict do nothing;
  end if;
  return '{}'::jsonb;
end $$;

create or replace function public.social_find_profiles(query text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare profiles jsonb;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  select coalesce(jsonb_agg(row_to_json(t)),'[]'::jsonb) into profiles from (
    select p.code, p.name from social_private.profiles p
    where p.sharing and char_length(trim(query)) between 2 and 32
      and strpos(lower(p.name), lower(trim(query))) > 0
      and p.id <> auth.uid()
    order by (lower(p.name) = lower(trim(query))) desc, lower(p.name), p.code
    limit 20
  ) t;
  return jsonb_build_object('profiles', profiles);
end $$;

create or replace function public.social_heartbeat(listened_ms bigint, track_id text, track_title text, track_artist text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare p social_private.profiles; credit bigint;
begin
  select * into p from social_private.profiles where id=auth.uid() for update;
  if p.id is null or not p.sharing then raise exception 'Sharing disabled'; end if;
  -- Server bounds credit: never accept arbitrary historical minutes or overlapping heartbeats.
  credit := least(greatest(coalesce(listened_ms,0),0), 30000,
    greatest(coalesce((extract(epoch from (now()-p.seen))*1000)::bigint,0),0));
  insert into social_private.listening(owner,week,ms)
    values(auth.uid(),date_trunc('week',now() at time zone 'UTC')::date,credit)
    on conflict(owner,week) do update set ms=social_private.listening.ms+excluded.ms;
  update social_private.profiles set seen=now(),
    track_id=left(coalesce(social_heartbeat.track_id,''),128),
    track_title=left(coalesce(social_heartbeat.track_title,''),256),
    track_artist=left(coalesce(social_heartbeat.track_artist,''),256) where id=auth.uid();
  return jsonb_build_object('code',p.code);
end $$;

create or replace function public.social_feed()
returns jsonb language plpgsql security definer set search_path = '' as $$
declare friends jsonb; leaders jsonb;
begin
  if not exists(select 1 from social_private.profiles where id=auth.uid() and sharing) then
    raise exception 'Sharing disabled';
  end if;
  select coalesce(jsonb_agg(row_to_json(t)),'[]'::jsonb) into friends from (
    select p.code,p.name,
      case when p.sharing and p.seen>now()-interval '45 seconds' then p.track_id else '' end as track_id,
      case when p.sharing and p.seen>now()-interval '45 seconds' then p.track_title else '' end as track_title,
      case when p.sharing and p.seen>now()-interval '45 seconds' then p.track_artist else '' end as track_artist
    from social_private.follows f join social_private.profiles p on p.id=f.friend
    where f.owner=auth.uid() order by p.name limit 100
  ) t;
  select coalesce(jsonb_agg(row_to_json(t)),'[]'::jsonb) into leaders from (
    select p.code, p.name, coalesce((sum(l.ms)::bigint / 1000), 0) as seconds
    from social_private.profiles p
    left join social_private.listening l on p.id = l.owner
    where p.sharing
    group by p.id, p.code, p.name
    order by coalesce(sum(l.ms), 0) desc, p.name
    limit 500
  ) t;
  return jsonb_build_object('friends',friends,'leaders',leaders);
end $$;

revoke all on function public.social_profile(text,boolean) from public,anon;
revoke all on function public.social_follow(text,boolean) from public,anon;
revoke all on function public.social_find_profiles(text) from public,anon;
revoke all on function public.social_heartbeat(bigint,text,text,text) from public,anon;
revoke all on function public.social_feed() from public,anon;
grant execute on function public.social_profile(text,boolean) to authenticated;
grant execute on function public.social_follow(text,boolean) to authenticated;
grant execute on function public.social_find_profiles(text) to authenticated;
grant execute on function public.social_heartbeat(bigint,text,text,text) to authenticated;
grant execute on function public.social_feed() to authenticated;
