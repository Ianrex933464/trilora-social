-- TRILORA media expansion: genres, categories, radio, playlists and favorites.
-- Non-destructive. Existing accounts, media, posts, messages and preferences stay untouched.

alter table public.media add column if not exists subcategory text not null default '';

create table if not exists public.genres (
  id uuid primary key default gen_random_uuid(),
  slug text not null unique,
  name jsonb not null,
  description jsonb not null default '{"en":"","ro":""}'::jsonb,
  group_key text not null default 'popular',
  icon text not null default 'music',
  sort_order integer not null default 0,
  active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists genres_group_idx on public.genres(group_key, sort_order);

create table if not exists public.media_categories (
  id uuid primary key default gen_random_uuid(),
  kind text not null check (kind in ('video','image')),
  slug text not null,
  name jsonb not null,
  description jsonb not null default '{"en":"","ro":""}'::jsonb,
  icon text not null default 'film',
  group_key text not null default 'general',
  sort_order integer not null default 0,
  active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (kind, slug)
);

create table if not exists public.media_subcategories (
  id uuid primary key default gen_random_uuid(),
  category_id uuid not null references public.media_categories(id) on delete cascade,
  slug text not null,
  name jsonb not null,
  sort_order integer not null default 0,
  active boolean not null default true,
  created_at timestamptz not null default now(),
  unique (category_id, slug)
);

create table if not exists public.radio_stations (
  id uuid primary key default gen_random_uuid(),
  slug text not null unique,
  name jsonb not null,
  description jsonb not null default '{"en":"","ro":""}'::jsonb,
  genre_slug text references public.genres(slug) on update cascade on delete set null,
  artwork_url text not null default '',
  sort_order integer not null default 0,
  active boolean not null default true,
  created_by uuid references public.profiles(id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists radio_stations_genre_idx on public.radio_stations(genre_slug);

create table if not exists public.radio_station_tracks (
  id uuid primary key default gen_random_uuid(),
  station_id uuid not null references public.radio_stations(id) on delete cascade,
  media_id uuid references public.media(id) on delete cascade,
  title text not null default '',
  artist text not null default '',
  album text not null default '',
  artwork_url text not null default '',
  audio_url text not null default '',
  duration integer not null default 0 check (duration >= 0),
  sort_order integer not null default 0,
  active boolean not null default true,
  created_by uuid references public.profiles(id) on delete set null,
  created_at timestamptz not null default now(),
  constraint radio_track_has_audio check (media_id is not null or length(trim(audio_url)) > 0)
);
create index if not exists radio_tracks_station_idx on public.radio_station_tracks(station_id, sort_order);
create index if not exists radio_tracks_media_idx on public.radio_station_tracks(media_id);

create table if not exists public.playlists (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references public.profiles(id) on delete cascade,
  kind text not null check (kind in ('music','video','image')),
  title text not null check (length(trim(title)) between 1 and 120),
  description text not null default '' check (length(description) <= 1000),
  cover_url text not null default '',
  visibility text not null default 'private' check (visibility in ('public','private')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists playlists_user_idx on public.playlists(user_id, kind, created_at desc);
create index if not exists playlists_public_idx on public.playlists(visibility, created_at desc);

create table if not exists public.playlist_items (
  id uuid primary key default gen_random_uuid(),
  playlist_id uuid not null references public.playlists(id) on delete cascade,
  media_id uuid not null references public.media(id) on delete cascade,
  position integer not null default 0,
  added_at timestamptz not null default now(),
  unique (playlist_id, media_id)
);
create index if not exists playlist_items_order_idx on public.playlist_items(playlist_id, position);
create index if not exists playlist_items_media_idx on public.playlist_items(media_id);

create table if not exists public.playlist_followers (
  playlist_id uuid not null references public.playlists(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (playlist_id, user_id)
);
create index if not exists playlist_followers_user_idx on public.playlist_followers(user_id);

create table if not exists public.user_favorites (
  user_id uuid not null default auth.uid() references public.profiles(id) on delete cascade,
  entity_type text not null check (entity_type in ('media','playlist','station','genre')),
  entity_id uuid not null,
  created_at timestamptz not null default now(),
  primary key (user_id, entity_type, entity_id)
);

create table if not exists public.user_playlist_settings (
  user_id uuid not null default auth.uid() references public.profiles(id) on delete cascade,
  playlist_id uuid not null references public.playlists(id) on delete cascade,
  shuffle_enabled boolean not null default false,
  pinned boolean not null default false,
  last_played_at timestamptz,
  updated_at timestamptz not null default now(),
  primary key (user_id, playlist_id)
);

-- Helpers keep playlist RLS non-recursive (playlist_items policy needs playlist visibility).
create or replace function public.trilora_can_view_playlist(p_playlist_id uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists(
    select 1 from public.playlists p
    where p.id = p_playlist_id and (p.visibility = 'public' or p.user_id = auth.uid() or public.is_admin())
  );
$$;
create or replace function public.trilora_owns_playlist(p_playlist_id uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists(select 1 from public.playlists p where p.id = p_playlist_id and p.user_id = auth.uid());
$$;
revoke all on function public.trilora_can_view_playlist(uuid) from public;
revoke all on function public.trilora_owns_playlist(uuid) from public;
grant execute on function public.trilora_can_view_playlist(uuid) to anon, authenticated;
grant execute on function public.trilora_owns_playlist(uuid) to authenticated;

alter table public.genres enable row level security;
alter table public.media_categories enable row level security;
alter table public.media_subcategories enable row level security;
alter table public.radio_stations enable row level security;
alter table public.radio_station_tracks enable row level security;
alter table public.playlists enable row level security;
alter table public.playlist_items enable row level security;
alter table public.playlist_followers enable row level security;
alter table public.user_favorites enable row level security;
alter table public.user_playlist_settings enable row level security;

drop policy if exists genres_select on public.genres;
create policy genres_select on public.genres for select to anon, authenticated using (active or public.is_admin());
drop policy if exists genres_admin on public.genres;
create policy genres_admin on public.genres for all to authenticated using (public.is_admin()) with check (public.is_admin());

drop policy if exists media_categories_select on public.media_categories;
create policy media_categories_select on public.media_categories for select to anon, authenticated using (active or public.is_admin());
drop policy if exists media_categories_admin on public.media_categories;
create policy media_categories_admin on public.media_categories for all to authenticated using (public.is_admin()) with check (public.is_admin());

drop policy if exists media_subcategories_select on public.media_subcategories;
create policy media_subcategories_select on public.media_subcategories for select to anon, authenticated using (active or public.is_admin());
drop policy if exists media_subcategories_admin on public.media_subcategories;
create policy media_subcategories_admin on public.media_subcategories for all to authenticated using (public.is_admin()) with check (public.is_admin());

drop policy if exists radio_stations_select on public.radio_stations;
create policy radio_stations_select on public.radio_stations for select to anon, authenticated using (active or public.is_admin());
drop policy if exists radio_stations_admin on public.radio_stations;
create policy radio_stations_admin on public.radio_stations for all to authenticated using (public.is_admin()) with check (public.is_admin());

drop policy if exists radio_tracks_select on public.radio_station_tracks;
create policy radio_tracks_select on public.radio_station_tracks for select to anon, authenticated using (active or public.is_admin());
drop policy if exists radio_tracks_admin on public.radio_station_tracks;
create policy radio_tracks_admin on public.radio_station_tracks for all to authenticated using (public.is_admin()) with check (public.is_admin());

drop policy if exists playlists_select on public.playlists;
create policy playlists_select on public.playlists for select to anon, authenticated
  using (visibility = 'public' or user_id = (select auth.uid()) or public.is_admin());
drop policy if exists playlists_insert on public.playlists;
create policy playlists_insert on public.playlists for insert to authenticated
  with check (user_id = (select auth.uid()));
drop policy if exists playlists_update on public.playlists;
create policy playlists_update on public.playlists for update to authenticated
  using (user_id = (select auth.uid()) or public.is_admin())
  with check (user_id = (select auth.uid()) or public.is_admin());
drop policy if exists playlists_delete on public.playlists;
create policy playlists_delete on public.playlists for delete to authenticated
  using (user_id = (select auth.uid()) or public.is_admin());

drop policy if exists playlist_items_select on public.playlist_items;
create policy playlist_items_select on public.playlist_items for select to anon, authenticated
  using (public.trilora_can_view_playlist(playlist_id));
drop policy if exists playlist_items_insert on public.playlist_items;
create policy playlist_items_insert on public.playlist_items for insert to authenticated
  with check (public.trilora_owns_playlist(playlist_id) or public.is_admin());
drop policy if exists playlist_items_update on public.playlist_items;
create policy playlist_items_update on public.playlist_items for update to authenticated
  using (public.trilora_owns_playlist(playlist_id) or public.is_admin())
  with check (public.trilora_owns_playlist(playlist_id) or public.is_admin());
drop policy if exists playlist_items_delete on public.playlist_items;
create policy playlist_items_delete on public.playlist_items for delete to authenticated
  using (public.trilora_owns_playlist(playlist_id) or public.is_admin());

drop policy if exists playlist_followers_select on public.playlist_followers;
create policy playlist_followers_select on public.playlist_followers for select to anon, authenticated
  using (public.trilora_can_view_playlist(playlist_id));
drop policy if exists playlist_followers_insert on public.playlist_followers;
create policy playlist_followers_insert on public.playlist_followers for insert to authenticated
  with check (user_id = (select auth.uid()) and public.trilora_can_view_playlist(playlist_id));
drop policy if exists playlist_followers_delete on public.playlist_followers;
create policy playlist_followers_delete on public.playlist_followers for delete to authenticated
  using (user_id = (select auth.uid()));

drop policy if exists user_favorites_own on public.user_favorites;
create policy user_favorites_own on public.user_favorites for all to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

drop policy if exists user_playlist_settings_own on public.user_playlist_settings;
create policy user_playlist_settings_own on public.user_playlist_settings for all to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

grant select on public.genres, public.media_categories, public.media_subcategories,
  public.radio_stations, public.radio_station_tracks, public.playlists, public.playlist_items,
  public.playlist_followers to anon, authenticated;
grant insert, update, delete on public.genres, public.media_categories, public.media_subcategories,
  public.radio_stations, public.radio_station_tracks, public.playlists, public.playlist_items,
  public.playlist_followers, public.user_favorites, public.user_playlist_settings to authenticated;
grant select on public.user_favorites, public.user_playlist_settings to anon, authenticated;
revoke insert, update, delete on public.genres, public.media_categories, public.media_subcategories,
  public.radio_stations, public.radio_station_tracks, public.playlists, public.playlist_items,
  public.playlist_followers, public.user_favorites, public.user_playlist_settings from anon;

drop trigger if exists genres_touch on public.genres;
create trigger genres_touch before update on public.genres for each row execute function public.set_updated_at();
drop trigger if exists media_categories_touch on public.media_categories;
create trigger media_categories_touch before update on public.media_categories for each row execute function public.set_updated_at();
drop trigger if exists radio_stations_touch on public.radio_stations;
create trigger radio_stations_touch before update on public.radio_stations for each row execute function public.set_updated_at();
drop trigger if exists playlists_touch on public.playlists;
create trigger playlists_touch before update on public.playlists for each row execute function public.set_updated_at();
drop trigger if exists user_playlist_settings_touch on public.user_playlist_settings;
create trigger user_playlist_settings_touch before update on public.user_playlist_settings for each row execute function public.set_updated_at();
