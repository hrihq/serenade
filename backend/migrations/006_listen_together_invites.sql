-- 006_listen_together_invites.sql
-- Table and RPC for inviting friends to Listen Together rooms.

create schema if not exists social_private;

create table if not exists social_private.listen_room_invites (
  id uuid primary key default gen_random_uuid(),
  room_code text not null,
  from_code text not null,
  from_name text not null,
  to_code text not null,
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '1 hour')
);

create index if not exists idx_listen_room_invites_to on social_private.listen_room_invites(to_code, expires_at);

alter table social_private.listen_room_invites enable row level security;
revoke all on social_private.listen_room_invites from public, anon, authenticated;

-- Send invite to a friend
create or replace function public.listen_room_invite(room_code text, friend_code text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
  v_sender_code text;
  v_sender_name text;
  v_clean_room text;
  v_clean_friend text;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  select code, name into v_sender_code, v_sender_name from social_private.profiles where id = auth.uid();
  if v_sender_code is null then
    v_sender_code := auth.uid()::text;
    v_sender_name := 'Teman Serenade';
  end if;

  v_clean_room := upper(trim(room_code));
  v_clean_friend := trim(friend_code);

  -- Clean up expired invites
  delete from social_private.listen_room_invites where expires_at <= now();

  insert into social_private.listen_room_invites(room_code, from_code, from_name, to_code)
  values(v_clean_room, v_sender_code, v_sender_name, v_clean_friend);

  return jsonb_build_object('success', true);
end $$;

-- Check and consume pending invites for currently authenticated user
create or replace function public.listen_room_check_invites()
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
  v_my_code text;
  v_invites jsonb;
begin
  if auth.uid() is null then return '[]'::jsonb; end if;
  select code into v_my_code from social_private.profiles where id = auth.uid();
  if v_my_code is null then return '[]'::jsonb; end if;

  select coalesce(jsonb_agg(row_to_json(t)), '[]'::jsonb) into v_invites from (
    select i.id, i.room_code, i.from_code, i.from_name, i.created_at
    from social_private.listen_room_invites i
    where i.to_code = v_my_code and i.expires_at > now()
    order by i.created_at desc
    limit 10
  ) t;

  -- Delete consumed invites
  delete from social_private.listen_room_invites where to_code = v_my_code;

  return v_invites;
end $$;

revoke all on function public.listen_room_invite(text, text) from public, anon;
revoke all on function public.listen_room_check_invites() from public, anon;
grant execute on function public.listen_room_invite(text, text) to authenticated;
grant execute on function public.listen_room_check_invites() to authenticated;

notify pgrst, 'reload schema';
