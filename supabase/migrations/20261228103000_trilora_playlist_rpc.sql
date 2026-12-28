-- TRILORA playlist, follow and favorite actions. Every function runs as the caller,
-- so Row Level Security decides which rows the account may change.

create or replace function public.trilora_create_playlist(
  p_kind text, p_title text, p_description text default '', p_visibility text default 'private', p_cover_url text default ''
) returns uuid
language plpgsql security invoker set search_path = public as $$
declare new_id uuid; clean_title text := left(trim(coalesce(p_title, '')), 120);
begin
  if auth.uid() is null then raise exception 'Sign in to continue.' using errcode = '42501'; end if;
  if p_kind not in ('music','video','image') then raise exception 'Invalid playlist kind.' using errcode = 'P0001'; end if;
  if length(clean_title) = 0 then raise exception 'Playlist title is required.' using errcode = 'P0001'; end if;
  if coalesce(p_visibility, 'private') not in ('public','private') then raise exception 'Invalid visibility.' using errcode = 'P0001'; end if;
  insert into public.playlists (user_id, kind, title, description, visibility, cover_url)
  values (auth.uid(), p_kind, clean_title, left(trim(coalesce(p_description, '')), 1000), coalesce(p_visibility, 'private'), left(trim(coalesce(p_cover_url, '')), 500))
  returning id into new_id;
  return new_id;
end $$;

create or replace function public.trilora_update_playlist(
  p_playlist_id uuid, p_title text default null, p_description text default null,
  p_visibility text default null, p_cover_url text default null
) returns void
language plpgsql security invoker set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'Sign in to continue.' using errcode = '42501'; end if;
  if not (public.trilora_owns_playlist(p_playlist_id) or public.is_admin()) then
    raise exception 'Playlist not found.' using errcode = 'P0002';
  end if;
  if p_visibility is not null and p_visibility not in ('public','private') then
    raise exception 'Invalid visibility.' using errcode = 'P0001';
  end if;
  update public.playlists set
    title = case when p_title is null then title else left(trim(p_title), 120) end,
    description = case when p_description is null then description else left(trim(p_description), 1000) end,
    visibility = coalesce(p_visibility, visibility),
    cover_url = case when p_cover_url is null then cover_url else left(trim(p_cover_url), 500) end
  where id = p_playlist_id;
  if p_title is not null and length(trim(p_title)) = 0 then raise exception 'Playlist title is required.' using errcode = 'P0001'; end if;
end $$;

create or replace function public.trilora_delete_playlist(p_playlist_id uuid) returns void
language plpgsql security invoker set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'Sign in to continue.' using errcode = '42501'; end if;
  delete from public.playlists where id = p_playlist_id;
  if not found then raise exception 'Playlist not found.' using errcode = 'P0002'; end if;
end $$;

create or replace function public.trilora_playlist_add_item(p_playlist_id uuid, p_media_id uuid) returns void
language plpgsql security invoker set search_path = public as $$
declare p_kind text; m_type text; next_pos integer;
begin
  if auth.uid() is null then raise exception 'Sign in to continue.' using errcode = '42501'; end if;
  if not (public.trilora_owns_playlist(p_playlist_id) or public.is_admin()) then
    raise exception 'Playlist not found.' using errcode = 'P0002';
  end if;
  select kind into p_kind from public.playlists where id = p_playlist_id;
  select type into m_type from public.media where id = p_media_id;
  if m_type is null then raise exception 'Media not found.' using errcode = 'P0002'; end if;
  if p_kind <> m_type then raise exception 'This item cannot be added to that playlist type.' using errcode = 'P0001'; end if;
  select coalesce(max(position) + 1, 0) into next_pos from public.playlist_items where playlist_id = p_playlist_id;
  insert into public.playlist_items (playlist_id, media_id, position)
  values (p_playlist_id, p_media_id, next_pos) on conflict (playlist_id, media_id) do nothing;
end $$;

create or replace function public.trilora_playlist_remove_item(p_playlist_id uuid, p_media_id uuid) returns void
language plpgsql security invoker set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'Sign in to continue.' using errcode = '42501'; end if;
  delete from public.playlist_items where playlist_id = p_playlist_id and media_id = p_media_id;
  if not found then raise exception 'Item is not in this playlist.' using errcode = 'P0002'; end if;
end $$;

create or replace function public.trilora_playlist_reorder(p_playlist_id uuid, p_media_ids uuid[]) returns void
language plpgsql security invoker set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'Sign in to continue.' using errcode = '42501'; end if;
  if not (public.trilora_owns_playlist(p_playlist_id) or public.is_admin()) then
    raise exception 'Playlist not found.' using errcode = 'P0002';
  end if;
  update public.playlist_items pi
  set position = u.ord - 1
  from unnest(coalesce(p_media_ids, array[]::uuid[])) with ordinality as u(media_id, ord)
  where pi.playlist_id = p_playlist_id and pi.media_id = u.media_id;
end $$;

create or replace function public.trilora_toggle_playlist_follow(p_playlist_id uuid) returns void
language plpgsql security invoker set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'Sign in to continue.' using errcode = '42501'; end if;
  if not public.trilora_can_view_playlist(p_playlist_id) then raise exception 'Playlist not found.' using errcode = 'P0002'; end if;
  delete from public.playlist_followers where playlist_id = p_playlist_id and user_id = auth.uid();
  if not found then
    insert into public.playlist_followers (playlist_id, user_id) values (p_playlist_id, auth.uid());
  end if;
end $$;

create or replace function public.trilora_toggle_favorite(p_entity_type text, p_entity_id uuid) returns void
language plpgsql security invoker set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'Sign in to continue.' using errcode = '42501'; end if;
  if p_entity_type is null or p_entity_type not in ('media','playlist','station','genre') then
    raise exception 'Invalid favorite type.' using errcode = 'P0001';
  end if;
  if p_entity_type = 'media' and not exists(select 1 from public.media where id = p_entity_id) then raise exception 'Media not found.' using errcode = 'P0002'; end if;
  if p_entity_type = 'playlist' and not public.trilora_can_view_playlist(p_entity_id) then raise exception 'Playlist not found.' using errcode = 'P0002'; end if;
  if p_entity_type = 'station' and not exists(select 1 from public.radio_stations where id = p_entity_id and active) then raise exception 'Station not found.' using errcode = 'P0002'; end if;
  if p_entity_type = 'genre' and not exists(select 1 from public.genres where id = p_entity_id and active) then raise exception 'Genre not found.' using errcode = 'P0002'; end if;
  delete from public.user_favorites where user_id = auth.uid() and entity_type = p_entity_type and entity_id = p_entity_id;
  if not found then
    insert into public.user_favorites (user_id, entity_type, entity_id) values (auth.uid(), p_entity_type, p_entity_id);
  end if;
end $$;

create or replace function public.trilora_set_playlist_settings(
  p_playlist_id uuid, p_shuffle boolean default null, p_pinned boolean default null
) returns void
language plpgsql security invoker set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'Sign in to continue.' using errcode = '42501'; end if;
  if not public.trilora_can_view_playlist(p_playlist_id) then raise exception 'Playlist not found.' using errcode = 'P0002'; end if;
  insert into public.user_playlist_settings (user_id, playlist_id, shuffle_enabled, pinned)
  values (auth.uid(), p_playlist_id, coalesce(p_shuffle, false), coalesce(p_pinned, false))
  on conflict (user_id, playlist_id) do update set
    shuffle_enabled = coalesce(p_shuffle, public.user_playlist_settings.shuffle_enabled),
    pinned = coalesce(p_pinned, public.user_playlist_settings.pinned);
end $$;

revoke all on function public.trilora_create_playlist(text,text,text,text,text) from public;
revoke all on function public.trilora_update_playlist(uuid,text,text,text,text) from public;
revoke all on function public.trilora_delete_playlist(uuid) from public;
revoke all on function public.trilora_playlist_add_item(uuid,uuid) from public;
revoke all on function public.trilora_playlist_remove_item(uuid,uuid) from public;
revoke all on function public.trilora_playlist_reorder(uuid,uuid[]) from public;
revoke all on function public.trilora_toggle_playlist_follow(uuid) from public;
revoke all on function public.trilora_toggle_favorite(text,uuid) from public;
revoke all on function public.trilora_set_playlist_settings(uuid,boolean,boolean) from public;
grant execute on function public.trilora_create_playlist(text,text,text,text,text) to authenticated;
grant execute on function public.trilora_update_playlist(uuid,text,text,text,text) to authenticated;
grant execute on function public.trilora_delete_playlist(uuid) to authenticated;
grant execute on function public.trilora_playlist_add_item(uuid,uuid) to authenticated;
grant execute on function public.trilora_playlist_remove_item(uuid,uuid) to authenticated;
grant execute on function public.trilora_playlist_reorder(uuid,uuid[]) to authenticated;
grant execute on function public.trilora_toggle_playlist_follow(uuid) to authenticated;
grant execute on function public.trilora_toggle_favorite(text,uuid) to authenticated;
grant execute on function public.trilora_set_playlist_settings(uuid,boolean,boolean) to authenticated;
