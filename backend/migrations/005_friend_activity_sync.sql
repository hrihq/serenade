-- Migration 005: Perpanjang toleransi aktif teman dari 45 detik ke 3 menit,
-- perbaiki social_follow agar memvalidasi profil sebelum insert (cegah HTTP 409),
-- dan reload schema pgrst.

create or replace function public.social_feed()
returns jsonb language plpgsql security definer set search_path = '' as $$
declare friends jsonb; leaders jsonb; followers jsonb;
begin
  if not exists(select 1 from social_private.profiles where id=auth.uid() and sharing) then
    raise exception 'Sharing disabled';
  end if;
  select coalesce(jsonb_agg(row_to_json(t)),'[]'::jsonb) into friends from (
    select p.code,p.name,
      case when p.sharing and p.seen > now() - interval '3 minutes' then p.track_id else '' end as track_id,
      case when p.sharing and p.seen > now() - interval '3 minutes' then p.track_title else '' end as track_title,
      case when p.sharing and p.seen > now() - interval '3 minutes' then p.track_artist else '' end as track_artist
    from social_private.follows f join social_private.profiles p on p.id=f.friend
    where f.owner=auth.uid() order by p.name limit 100
  ) t;
  select coalesce(jsonb_agg(row_to_json(t)),'[]'::jsonb) into leaders from (
    select p.code,p.name,(sum(l.ms)::bigint/1000) as seconds from social_private.listening l
    join social_private.profiles p on p.id=l.owner
    where l.owner in (select friend from social_private.follows where owner=auth.uid()) or l.owner=auth.uid()
    group by p.code,p.name order by seconds desc limit 20
  ) t;
  select coalesce(jsonb_agg(row_to_json(t)),'[]'::jsonb) into followers from (
    select p.code,p.name
    from social_private.follows f join social_private.profiles p on p.id=f.owner
    where f.friend=auth.uid() order by p.name limit 100
  ) t;
  return jsonb_build_object('friends',friends,'leaders',leaders,'followers',followers);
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
    insert into social_private.follows(owner, friend) values(auth.uid(), target) on conflict do nothing;
  end if;
  return '{}'::jsonb;
end $$;

revoke all on function public.social_feed() from public,anon;
grant execute on function public.social_feed() to authenticated;

revoke all on function public.social_follow(text, boolean) from public,anon;
grant execute on function public.social_follow(text, boolean) to authenticated;

notify pgrst, 'reload schema';
