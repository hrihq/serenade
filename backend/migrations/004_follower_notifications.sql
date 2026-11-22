-- 004_follower_notifications.sql
-- Run in Supabase SQL Editor to enable follower notifications in social feed.
create schema if not exists social_private;

alter table social_private.follows add column if not exists created_at timestamptz not null default now();

create or replace function public.social_feed()
returns jsonb language plpgsql security definer set search_path = '' as $$
declare friends jsonb; leaders jsonb; followers jsonb;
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
    select p.code,p.name,(sum(l.ms)::bigint/1000) as seconds from social_private.listening l
    join social_private.profiles p on p.id=l.owner where p.sharing
      and l.ms>0
    group by p.id,p.code,p.name
    order by sum(l.ms) desc,p.code limit 50
  ) t;
  select coalesce(jsonb_agg(row_to_json(t)),'[]'::jsonb) into followers from (
    select p.code,p.name,f.created_at
    from social_private.follows f join social_private.profiles p on p.id=f.owner
    where f.friend=auth.uid() order by f.created_at desc limit 50
  ) t;
  return jsonb_build_object('friends',friends,'leaders',leaders,'followers',followers);
end $$;

revoke all on function public.social_feed() from public,anon;
grant execute on function public.social_feed() to authenticated;
notify pgrst, 'reload schema';
