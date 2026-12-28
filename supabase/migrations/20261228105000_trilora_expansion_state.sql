-- Add the shared library, radio and playlist data to the existing app_state() contract.
-- The original app_state() becomes app_state_core(); the new app_state() merges both results.

alter function public.app_state() rename to app_state_core;
revoke all on function public.app_state_core() from public;
grant execute on function public.app_state_core() to anon, authenticated;

create or replace function public.trilora_library_state() returns jsonb
language sql stable security invoker set search_path = public as $$
  select jsonb_build_object(
    'genres', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', g.id, 'slug', g.slug, 'name', g.name, 'description', g.description,
        'groupKey', g.group_key, 'icon', g.icon, 'sortOrder', g.sort_order, 'active', g.active
      ) order by g.sort_order, g.slug)
      from public.genres g
    ), '[]'::jsonb),
    'categories', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', c.id, 'kind', c.kind, 'slug', c.slug, 'name', c.name, 'description', c.description,
        'icon', c.icon, 'groupKey', c.group_key, 'sortOrder', c.sort_order, 'active', c.active,
        'subcategories', coalesce((
          select jsonb_agg(jsonb_build_object('id', s.id, 'slug', s.slug, 'name', s.name, 'sortOrder', s.sort_order) order by s.sort_order, s.slug)
          from public.media_subcategories s where s.category_id = c.id
        ), '[]'::jsonb)
      ) order by c.kind, c.sort_order, c.slug)
      from public.media_categories c
    ), '[]'::jsonb),
    'mediaSubcategories', coalesce((
      select jsonb_agg(jsonb_build_object('mediaId', m.id, 'subcategory', m.subcategory))
      from public.media m where coalesce(m.subcategory, '') <> ''
    ), '[]'::jsonb),
    'radioStations', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', s.id, 'slug', s.slug, 'name', s.name, 'description', s.description,
        'genreSlug', s.genre_slug, 'artworkUrl', s.artwork_url, 'sortOrder', s.sort_order, 'active', s.active,
        'tracks', coalesce((
          select jsonb_agg(jsonb_build_object(
            'id', x.id, 'source', x.source, 'mediaId', x.media_id, 'title', x.title, 'artist', x.artist,
            'album', x.album, 'artworkUrl', x.artwork_url, 'audioUrl', x.audio_url, 'duration', x.duration
          ) order by x.sort_order, x.title)
          from (
            select t.id::text as id, 'curated'::text as source, t.media_id,
              coalesce(nullif(t.title, ''), m.title->>'en', 'Untitled') as title,
              coalesce(nullif(t.artist, ''), pr.name, 'TRILORA artist') as artist,
              coalesce(nullif(t.album, ''), m.category, '') as album,
              coalesce(nullif(t.artwork_url, ''), nullif(m.thumb, ''), '/images/mp3-thumbnail.jpg') as artwork_url,
              coalesce(nullif(t.audio_url, ''), m.file_url) as audio_url,
              coalesce(nullif(t.duration, 0), m.duration, 0) as duration, t.sort_order
            from public.radio_station_tracks t
            left join public.media m on m.id = t.media_id
            left join public.profiles pr on pr.id = m.user_id
            where t.station_id = s.id and t.active and coalesce(nullif(t.audio_url, ''), m.file_url, '') <> ''
            union all
            select m.id::text, 'media', m.id, m.title->>'en', pr.name, m.category,
              coalesce(nullif(m.thumb, ''), '/images/mp3-thumbnail.jpg'), m.file_url, m.duration, 1000
            from public.media m join public.profiles pr on pr.id = m.user_id
            where m.type = 'music' and m.category = s.genre_slug and coalesce(m.file_url, '') <> ''
              and not exists(select 1 from public.radio_station_tracks t where t.station_id = s.id and t.media_id = m.id and t.active)
          ) x
        ), '[]'::jsonb)
      ) order by s.sort_order, s.slug)
      from public.radio_stations s
    ), '[]'::jsonb),
    'playlists', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', p.id, 'userId', p.user_id, 'kind', p.kind, 'title', p.title, 'description', p.description,
        'coverUrl', p.cover_url, 'visibility', p.visibility, 'createdAt', p.created_at, 'updatedAt', p.updated_at,
        'items', coalesce((
          select jsonb_agg(jsonb_build_object('mediaId', pi.media_id, 'position', pi.position) order by pi.position)
          from public.playlist_items pi where pi.playlist_id = p.id
        ), '[]'::jsonb),
        'followerCount', (select count(*) from public.playlist_followers pf where pf.playlist_id = p.id),
        'isFollowing', exists(select 1 from public.playlist_followers pf where pf.playlist_id = p.id and pf.user_id = auth.uid())
      ) order by p.created_at desc)
      from public.playlists p
    ), '[]'::jsonb),
    'favorites', case when auth.uid() is null then '[]'::jsonb else coalesce((
      select jsonb_agg(jsonb_build_object('entityType', f.entity_type, 'entityId', f.entity_id))
      from public.user_favorites f where f.user_id = auth.uid()
    ), '[]'::jsonb) end,
    'playlistSettings', case when auth.uid() is null then '[]'::jsonb else coalesce((
      select jsonb_agg(jsonb_build_object(
        'playlistId', ps.playlist_id, 'shuffleEnabled', ps.shuffle_enabled, 'pinned', ps.pinned, 'lastPlayedAt', ps.last_played_at
      ))
      from public.user_playlist_settings ps where ps.user_id = auth.uid()
    ), '[]'::jsonb) end
  );
$$;
revoke all on function public.trilora_library_state() from public;
grant execute on function public.trilora_library_state() to anon, authenticated;

create or replace function public.app_state() returns jsonb
language sql stable security invoker set search_path = public as $$
  select public.app_state_core() || public.trilora_library_state();
$$;
revoke all on function public.app_state() from public;
grant execute on function public.app_state() to anon, authenticated;

-- Media registration now stores an optional subcategory. The default keeps old clients compatible.
drop function public.trilora_register_media(text, text, text, text, text, text, text, integer);
create function public.trilora_register_media(
  p_type text, p_title text, p_description text, p_category text, p_thumb text,
  p_file_url text default '', p_mime_type text default null, p_duration integer default 0, p_subcategory text default ''
) returns uuid
language plpgsql security invoker set search_path = public as $$
declare new_id uuid; clean_title text := left(trim(coalesce(p_title, '')), 160); clean_desc text := left(trim(coalesce(p_description, '')), 1000);
begin
  if auth.uid() is null then raise exception 'Sign in to continue.' using errcode = '42501'; end if;
  if p_type not in ('video','music','image') then raise exception 'Invalid media type.' using errcode = 'P0001'; end if;
  if length(clean_title) = 0 then raise exception 'Title is required.' using errcode = 'P0001'; end if;
  insert into public.media (user_id, type, title, description, category, subcategory, thumb, file_url, mime_type, duration)
  values (auth.uid(), p_type, jsonb_build_object('en', clean_title, 'ro', clean_title),
    jsonb_build_object('en', clean_desc, 'ro', clean_desc), coalesce(nullif(p_category, ''), 'other'),
    left(trim(coalesce(p_subcategory, '')), 80), coalesce(p_thumb, ''), coalesce(p_file_url, ''), p_mime_type, greatest(coalesce(p_duration, 0), 0))
  returning id into new_id;
  return new_id;
end $$;
revoke all on function public.trilora_register_media(text, text, text, text, text, text, text, integer, text) from public;
grant execute on function public.trilora_register_media(text, text, text, text, text, text, text, integer, text) to authenticated;
