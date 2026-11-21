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

create or replace function public.social_profile(display_name text, sharing boolean)
returns jsonb language plpgsql security definer set search_path = '' as $$
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  insert into social_private.profiles(id,name,sharing) values(auth.uid(),trim(display_name),sharing)
  on conflict(id) do update set name=excluded.name, sharing=excluded.sharing,
    track_id='',track_title='',track_artist='',seen=null;
  return '{}'::jsonb;
end $$;

create or replace function public.social_follow(friend_code text, remove_friend boolean default false)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare target uuid;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  select id into target from social_private.profiles where code=trim(friend_code);
  if target is null or target=auth.uid() then raise exception 'Invalid friend code'; end if;
  if remove_friend then
    delete from social_private.follows where owner=auth.uid() and friend=target;
  else
    if (select count(*) from social_private.follows where owner=auth.uid()) >= 100 then
      raise exception 'Friend limit reached';
    end if;
    insert into social_private.follows values(auth.uid(),target) on conflict do nothing;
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
    select p.code,p.name,(l.ms/1000) as seconds from social_private.listening l
    join social_private.profiles p on p.id=l.owner where p.sharing
      and l.week=date_trunc('week',now() at time zone 'UTC')::date and l.ms>0
    order by l.ms desc,p.code limit 50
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
