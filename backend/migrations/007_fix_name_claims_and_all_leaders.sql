-- 007_fix_name_claims_and_all_leaders.sql
-- 1. Fix orphan name lockouts: if a re-authenticated or re-installed user saves their
--    previous name, transfer ownership (listening history + follows) instead of throwing SOCIAL_NAME_TAKEN.
--    Crucial fix: upsert auth.uid() into profiles FIRST before transferring child FK records (listening, follows).
-- 2. Show ALL users in leaderboard: use LEFT JOIN on listening so users with 0 seconds also appear.

begin;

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

  -- If turning off sharing for existing profile
  if not sharing and exists(select 1 from social_private.profiles where id = auth.uid()) then
    update social_private.profiles set sharing = false, track_id = '', track_title = '', track_artist = '', seen = null where id = auth.uid();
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

create or replace function public.social_feed()
returns jsonb language plpgsql security definer set search_path = '' as $$
declare friends jsonb; leaders jsonb;
begin
  if not exists(select 1 from social_private.profiles where id=auth.uid() and sharing) then
    raise exception 'Sharing disabled';
  end if;

  -- Friends list (people the current user follows)
  select coalesce(jsonb_agg(row_to_json(t)),'[]'::jsonb) into friends from (
    select p.code, p.name,
      case when p.sharing and p.seen > now() - interval '45 seconds' then p.track_id else '' end as track_id,
      case when p.sharing and p.seen > now() - interval '45 seconds' then p.track_title else '' end as track_title,
      case when p.sharing and p.seen > now() - interval '45 seconds' then p.track_artist else '' end as track_artist
    from social_private.follows f join social_private.profiles p on p.id = f.friend
    where f.owner = auth.uid() order by p.name limit 200
  ) t;

  -- Leaderboard: ALL users who have sharing enabled (even with 0 seconds)
  select coalesce(jsonb_agg(row_to_json(t)),'[]'::jsonb) into leaders from (
    select p.code, p.name, coalesce((sum(l.ms)::bigint / 1000), 0) as seconds
    from social_private.profiles p
    left join social_private.listening l on p.id = l.owner
    where p.sharing
    group by p.id, p.code, p.name
    order by coalesce(sum(l.ms), 0) desc, p.name
    limit 500
  ) t;

  return jsonb_build_object('friends', friends, 'leaders', leaders);
end $$;

revoke all on function public.social_profile(text, boolean) from public, anon;
revoke all on function public.social_feed() from public, anon;
grant execute on function public.social_profile(text, boolean) to authenticated;
grant execute on function public.social_feed() to authenticated;

notify pgrst, 'reload schema';
commit;
