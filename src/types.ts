export type Locale = 'en' | 'ro';
export type Theme = 'light' | 'dark';
export type MediaType = 'video' | 'music' | 'image';

export interface LText {
  en: string;
  ro: string;
}

export interface ProfileMusic {
  source: 'spotify' | 'deezer';
  title: string;
  artist: string;
  artwork: string;
  url: string;
  deezerId: number | null;
  spotifyId: string;
  duration: number;
  previewUrl?: string;
}

export interface User {
  id: string;
  username: string;
  name: string;
  email?: string;
  passwordHash?: string;
  verified?: boolean;
  role?: string;
  color: string;
  vip?: boolean;
  bio: LText;
  location: string;
  joined: string;
  following: string[];
  followers: string[];
  avatarUrl?: string;
  bannerUrl?: string;
  tagline?: string;
  profileMusic?: ProfileMusic | null;
}

export interface MediaItem {
  id: string;
  type: MediaType;
  title: LText;
  description: LText;
  userId: string;
  category: string;
  subcategory?: string;
  thumb: string;
  fileUrl?: string;
  mimeType?: string;
  duration: number;
  views: number;
  likes: string[];
  createdAt: string;
  tags: string[];
  featured?: boolean;
  collectionId?: string;
}

export interface Post {
  id: string;
  userId: string;
  text: LText;
  createdAt: string;
  likes: string[];
}

export interface Comment {
  id: string;
  mediaId: string;
  userId: string;
  text: LText;
  createdAt: string;
}

export interface Message {
  id: string;
  from: string;
  to: string;
  text: LText;
  createdAt: string;
  read: boolean;
}

export interface Group {
  id: string;
  name: LText;
  description: LText;
  thumb: string;
  members: string[];
  memberCount: number;
  category: LText;
}

export interface Collection {
  id: string;
  title: LText;
  cover: string;
  kind: 'audio' | 'video';
  minutes: number;
  userId: string;
}

export interface AppNotification {
  id: string;
  icon: 'heart' | 'user' | 'comment' | 'upload' | 'message';
  text: LText;
  href: string;
  createdAt: string;
  read: boolean;
}

export interface Genre {
  id: string;
  slug: string;
  name: LText;
  description: LText;
  groupKey: string;
  icon: string;
  sortOrder: number;
  active: boolean;
}

export interface MediaCategory {
  id: string;
  kind: 'video' | 'image';
  slug: string;
  name: LText;
  description: LText;
  icon: string;
  groupKey: string;
  sortOrder: number;
  active: boolean;
  subcategories: { id: string; slug: string; name: LText; sortOrder: number }[];
}

export interface RadioTrack {
  id: string;
  source: 'curated' | 'media' | string;
  mediaId?: string | null;
  title: string;
  artist: string;
  album: string;
  artworkUrl: string;
  audioUrl: string;
  duration: number;
}

export interface RadioStation {
  id: string;
  slug: string;
  name: LText;
  description: LText;
  genreSlug: string | null;
  artworkUrl: string;
  sortOrder: number;
  active: boolean;
  tracks: RadioTrack[];
}

export interface Playlist {
  id: string;
  userId: string;
  kind: MediaType;
  title: string;
  description: string;
  coverUrl: string;
  visibility: 'public' | 'private';
  createdAt: string;
  updatedAt: string;
  items: { mediaId: string; position: number }[];
  followerCount: number;
  isFollowing: boolean;
}

export interface FavoriteRef {
  entityType: 'media' | 'playlist' | 'station' | 'genre';
  entityId: string;
}

export interface PlaylistSetting {
  playlistId: string;
  shuffleEnabled: boolean;
  pinned: boolean;
  lastPlayedAt?: string | null;
}

export interface AppState {
  version: number;
  users: User[];
  media: MediaItem[];
  posts: Post[];
  comments: Comment[];
  messages: Message[];
  groups: Group[];
  collections: Collection[];
  notifications: AppNotification[];
  genres?: Genre[];
  categories?: MediaCategory[];
  radioStations?: RadioStation[];
  playlists?: Playlist[];
  favorites?: FavoriteRef[];
  playlistSettings?: PlaylistSetting[];
  currentUserId: string | null;
  locale: Locale;
  theme: Theme;
}

export interface SearchResult {
  media: MediaItem[];
  users: User[];
  groups: Group[];
}

export interface ToastMessage {
  id: number;
  text: string;
}
