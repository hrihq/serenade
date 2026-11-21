begin;

create or replace function public.social_find_profiles(query text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare profiles jsonb;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  select coalesce(jsonb_agg(row_to_json(t)), '[]'::jsonb) into profiles from (
    select p.code, p.name from social_private.profiles p
    where p.sharing and char_length(trim(query)) between 2 and 32
      and strpos(lower(p.name), lower(trim(query))) > 0
      and p.id <> auth.uid()
    order by (lower(p.name) = lower(trim(query))) desc, lower(p.name), p.code
    limit 20
  ) t;
  return jsonb_build_object('profiles', profiles);
end $$;

revoke all on function public.social_find_profiles(text) from public, anon;
grant execute on function public.social_find_profiles(text) to authenticated;
notify pgrst, 'reload schema';

commit;
