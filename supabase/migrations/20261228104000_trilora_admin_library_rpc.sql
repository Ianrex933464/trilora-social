-- Administrator tools for genres and radio stations. Each function refuses non-admin callers.
create or replace function public.trilora_admin_save_genre(
  p_slug text, p_name_en text, p_name_ro text, p_desc_en text default '', p_desc_ro text default '',
  p_group_key text default 'popular', p_icon text default 'music', p_sort_order integer default 0, p_active boolean default true
) returns void
language plpgsql security definer set search_path = public as $$
declare clean_slug text := lower(trim(coalesce(p_slug, '')));
begin
  if not public.is_admin() then raise exception 'Administrator access is required.' using errcode = '42501'; end if;
  if clean_slug !~ '^[a-z0-9-]{2,50}$' then raise exception 'Slug must use lowercase letters, numbers and hyphens.' using errcode = 'P0001'; end if;
  if length(trim(coalesce(p_name_en, ''))) = 0 or length(trim(coalesce(p_name_ro, ''))) = 0 then raise exception 'Genre names are required.' using errcode = 'P0001'; end if;
  insert into public.genres (slug, name, description, group_key, icon, sort_order, active)
  values (clean_slug,
    jsonb_build_object('en', left(trim(p_name_en), 80), 'ro', left(trim(p_name_ro), 80)),
    jsonb_build_object('en', left(trim(coalesce(p_desc_en, '')), 300), 'ro', left(trim(coalesce(p_desc_ro, '')), 300)),
    coalesce(nullif(trim(p_group_key), ''), 'popular'), coalesce(nullif(trim(p_icon), ''), 'music'), coalesce(p_sort_order, 0), coalesce(p_active, true))
  on conflict (slug) do update set name = excluded.name, description = excluded.description, group_key = excluded.group_key,
    icon = excluded.icon, sort_order = excluded.sort_order, active = excluded.active;
end $$;

create or replace function public.trilora_admin_delete_genre(p_slug text) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'Administrator access is required.' using errcode = '42501'; end if;
  delete from public.genres where slug = lower(trim(coalesce(p_slug, '')));
  if not found then raise exception 'Genre not found.' using errcode = 'P0002'; end if;
end $$;

create or replace function public.trilora_admin_save_station(
  p_slug text, p_name_en text, p_name_ro text, p_genre_slug text default null, p_desc_en text default '', p_desc_ro text default '',
  p_artwork_url text default '', p_sort_order integer default 0, p_active boolean default true
) returns uuid
language plpgsql security definer set search_path = public as $$
declare clean_slug text := lower(trim(coalesce(p_slug, ''))); station_id uuid; genre text := nullif(trim(coalesce(p_genre_slug, '')), '');
begin
  if not public.is_admin() then raise exception 'Administrator access is required.' using errcode = '42501'; end if;
  if clean_slug !~ '^[a-z0-9-]{2,50}$' then raise exception 'Slug must use lowercase letters, numbers and hyphens.' using errcode = 'P0001'; end if;
  if length(trim(coalesce(p_name_en, ''))) = 0 or length(trim(coalesce(p_name_ro, ''))) = 0 then raise exception 'Station names are required.' using errcode = 'P0001'; end if;
  if genre is not null and not exists(select 1 from public.genres where slug = genre) then raise exception 'Genre not found.' using errcode = 'P0002'; end if;
  insert into public.radio_stations (slug, name, description, genre_slug, artwork_url, sort_order, active, created_by)
  values (clean_slug,
    jsonb_build_object('en', left(trim(p_name_en), 80), 'ro', left(trim(p_name_ro), 80)),
    jsonb_build_object('en', left(trim(coalesce(p_desc_en, '')), 300), 'ro', left(trim(coalesce(p_desc_ro, '')), 300)),
    genre, left(trim(coalesce(p_artwork_url, '')), 500), coalesce(p_sort_order, 0), coalesce(p_active, true), auth.uid())
  on conflict (slug) do update set name = excluded.name, description = excluded.description, genre_slug = excluded.genre_slug,
    artwork_url = excluded.artwork_url, sort_order = excluded.sort_order, active = excluded.active
  returning id into station_id;
  return station_id;
end $$;

create or replace function public.trilora_admin_delete_station(p_slug text) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'Administrator access is required.' using errcode = '42501'; end if;
  delete from public.radio_stations where slug = lower(trim(coalesce(p_slug, '')));
  if not found then raise exception 'Station not found.' using errcode = 'P0002'; end if;
end $$;

create or replace function public.trilora_admin_add_radio_track(
  p_station_id uuid, p_title text, p_artist text default '', p_album text default '',
  p_artwork_url text default '', p_audio_url text default '', p_duration integer default 0
) returns uuid
language plpgsql security definer set search_path = public as $$
declare new_id uuid;
begin
  if not public.is_admin() then raise exception 'Administrator access is required.' using errcode = '42501'; end if;
  if length(trim(coalesce(p_title, ''))) = 0 or length(trim(coalesce(p_audio_url, ''))) = 0 then
    raise exception 'Track title and audio URL are required.' using errcode = 'P0001';
  end if;
  if not exists(select 1 from public.radio_stations where id = p_station_id) then raise exception 'Station not found.' using errcode = 'P0002'; end if;
  insert into public.radio_station_tracks (station_id, title, artist, album, artwork_url, audio_url, duration, created_by)
  values (p_station_id, left(trim(p_title), 160), left(trim(coalesce(p_artist, '')), 160), left(trim(coalesce(p_album, '')), 160),
    left(trim(coalesce(p_artwork_url, '')), 500), left(trim(p_audio_url), 1000), greatest(coalesce(p_duration, 0), 0), auth.uid())
  returning id into new_id;
  return new_id;
end $$;

create or replace function public.trilora_admin_remove_radio_track(p_track_id uuid) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'Administrator access is required.' using errcode = '42501'; end if;
  delete from public.radio_station_tracks where id = p_track_id;
  if not found then raise exception 'Track not found.' using errcode = 'P0002'; end if;
end $$;

revoke all on function public.trilora_admin_save_genre(text,text,text,text,text,text,text,integer,boolean) from public;
revoke all on function public.trilora_admin_delete_genre(text) from public;
revoke all on function public.trilora_admin_save_station(text,text,text,text,text,text,text,integer,boolean) from public;
revoke all on function public.trilora_admin_delete_station(text) from public;
revoke all on function public.trilora_admin_add_radio_track(uuid,text,text,text,text,text,integer) from public;
revoke all on function public.trilora_admin_remove_radio_track(uuid) from public;
grant execute on function public.trilora_admin_save_genre(text,text,text,text,text,text,text,integer,boolean) to authenticated;
grant execute on function public.trilora_admin_delete_genre(text) to authenticated;
grant execute on function public.trilora_admin_save_station(text,text,text,text,text,text,text,integer,boolean) to authenticated;
grant execute on function public.trilora_admin_delete_station(text) to authenticated;
grant execute on function public.trilora_admin_add_radio_track(uuid,text,text,text,text,text,integer) to authenticated;
grant execute on function public.trilora_admin_remove_radio_track(uuid) to authenticated;
