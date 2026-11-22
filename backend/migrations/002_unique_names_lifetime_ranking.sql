begin;
create schema if not exists social_private;
lock table social_private.profiles in share row exclusive mode;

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
declare normalized text := lower(trim(display_name)); claimed uuid;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if display_name is null or char_length(trim(display_name)) not between 2 and 32 then
    raise exception using message = 'SOCIAL_NAME_INVALID', errcode = 'P0001';
  end if;
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(auth.uid()::text, 0));
  if not sharing and exists(select 1 from social_private.profiles where id=auth.uid() and name=trim(display_name)) then
    update social_private.profiles set sharing=false, track_id='', track_title='', track_artist='', seen=null where id=auth.uid();
    return '{}'::jsonb;
  end if;
  insert into social_private.name_claims as claims(name_key, owner) values(normalized, auth.uid())
    on conflict(name_key) do update set owner=excluded.owner where claims.owner=excluded.owner
    returning owner into claimed;
  if claimed is null then
    raise exception using message = 'SOCIAL_NAME_TAKEN', errcode = 'P0001';
  end if;
  if exists(select 1 from social_private.profiles where id<>auth.uid() and lower(trim(name))=normalized) then
    raise exception using message = 'SOCIAL_NAME_TAKEN', errcode = 'P0001';
  end if;
  insert into social_private.profiles(id,name,sharing) values(auth.uid(),trim(display_name),sharing)
  on conflict(id) do update set name=excluded.name, sharing=excluded.sharing,
    track_id='',track_title='',track_artist='',seen=null;
  delete from social_private.name_claims where owner=auth.uid() and name_key<>normalized;
  return '{}'::jsonb;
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
    select p.code,p.name,(sum(l.ms)::bigint/1000) as seconds from social_private.listening l
    join social_private.profiles p on p.id=l.owner where p.sharing
      and l.ms>0
    group by p.id,p.code,p.name
    order by sum(l.ms) desc,p.code limit 50
  ) t;
  return jsonb_build_object('friends',friends,'leaders',leaders);
end $$;

revoke all on function public.social_profile(text,boolean) from public,anon;
revoke all on function public.social_feed() from public,anon;
grant execute on function public.social_profile(text,boolean) to authenticated;
grant execute on function public.social_feed() to authenticated;
notify pgrst, 'reload schema';
commit;
