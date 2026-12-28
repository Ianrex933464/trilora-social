import { useState } from 'react';
import { assetUrl } from '../api';
import { formatJoinDate } from '../i18n';
import { useStore } from '../store';
import { Icon } from '../components/Icons';
import { MediaCard, PostItem } from '../components/Media';
import { Avatar, PixelPal, VipBadge } from '../components/ui';
import { ProfileSong } from '../components/ProfileMusic';

type ProfileTab = 'uploads' | 'posts' | 'playlists' | 'about' | 'friends';

export function ProfilePage({ username }: { username: string }) {
  const { state, currentUser, L, t, toggleFollow } = useStore();
  const [tab, setTab] = useState<ProfileTab>('uploads');

  const user = state.users.find((candidate) => candidate.username.toLowerCase() === username.toLowerCase());

  if (!user) {
    return (
      <div className="sheet">
        <div className="empty-box not-found-box">
          <span className="empty-icon"><Icon name="user" size={34} /></span>
          <h1>{t('profile.notFound')}</h1>
          <p>{t('profile.notFoundText')}</p>
          <a href="#/members" className="btn btn-primary">
            <Icon name="users" size={13} /> {t('members.title')}
          </a>
        </div>
      </div>
    );
  }

  const isSelf = currentUser?.id === user.id;
  const isFollowing = Boolean(currentUser?.following.includes(user.id));
  const uploads = state.media
    .filter((item) => item.userId === user.id)
    .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());
  const posts = state.posts
    .filter((post) => post.userId === user.id)
    .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());
  const playlists = (state.playlists ?? [])
    .filter((playlist) => playlist.userId === user.id && (isSelf || playlist.visibility === 'public'))
    .sort((a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime());
  const mutualFriends = state.users.filter(
    (candidate) => candidate.id !== user.id && user.following.includes(candidate.id) && user.followers.includes(candidate.id),
  );
  const tabs: ProfileTab[] = ['uploads', 'posts', 'playlists', 'about', 'friends'];

  return (
    <div className="sheet profile-sheet">
      <div
        className={`profile-cover ${user.bannerUrl ? 'has-banner' : ''}`}
        style={{
          ['--user-color' as string]: user.color,
          ...(user.bannerUrl ? { backgroundImage: `url(${assetUrl(user.bannerUrl)})` } : {}),
        }}
      >
        <span className="profile-cover-stripes" aria-hidden="true" />
        <span className="profile-cover-pal" aria-hidden="true">
          <PixelPal variant="green" />
        </span>
        <span className="profile-cover-year" aria-hidden="true">est. {new Date(user.joined).getFullYear()}</span>
      </div>

      <div className="profile-head">
        <div className="profile-avatar-wrap">
          <Avatar user={user} size={92} className="profile-avatar" />
        </div>
        <div className="profile-identity">
          <div className="profile-name-row">
            <h1>{user.name}</h1>
            {user.vip && <VipBadge />}
          </div>
          <p className="profile-handle">
            @{user.username} <span aria-hidden="true">·</span> {t('profile.from', { city: user.location })}
          </p>
          {user.tagline && <p className="profile-tagline">{user.tagline}</p>}
          <p className="profile-bio">{L(user.bio)}</p>
        </div>
        <div className="profile-actions">
          {isSelf ? (
            <span className="self-chip"><Icon name="check" size={12} /> {t('nav.profile')}</span>
          ) : (
            <button
              type="button"
              className={`btn ${isFollowing ? 'btn-ghost' : 'btn-primary'}`}
              onClick={() => toggleFollow(user.id)}
            >
              <Icon name={isFollowing ? 'check' : 'plus'} size={13} />
              {isFollowing ? t('profile.followingBtn') : t('profile.followBtn')}
            </button>
          )}
          <a className="btn btn-ghost" href={`#/messages/${user.username}`}>
            <Icon name="message" size={13} /> {t('profile.messageBtn')}
          </a>
        </div>
      </div>

      <ProfileSong key={user.id} user={user} />

      <div className="profile-stats">
        <div>
          <strong>{uploads.length}</strong>
          <span>{t('profile.uploads')}</span>
        </div>
        <div>
          <strong>{user.followers.length}</strong>
          <span>{t('profile.followers')}</span>
        </div>
        <div>
          <strong>{user.following.length}</strong>
          <span>{t('profile.following')}</span>
        </div>
        <div className="profile-joined">
          <Icon name="clock" size={13} /> {t('profile.memberSince', { date: formatJoinDate(user.joined, state.locale) })}
        </div>
      </div>

      {isSelf && <p className="profile-self-note"><Icon name="info" size={12} /> {t('profile.selfNote')}</p>}

      <div className="profile-tabs" role="tablist" aria-label={user.name}>
        {tabs.map((key) => (
          <button
            key={key}
            type="button"
            role="tab"
            aria-selected={tab === key}
            className={`sheet-tab ${tab === key ? 'active' : ''}`}
            onClick={() => setTab(key)}
          >
            {t(`profile.tabs.${key}`)}
            {key === 'uploads' && <span className="tab-count">{uploads.length}</span>}
            {key === 'posts' && <span className="tab-count">{posts.length}</span>}
            {key === 'playlists' && <span className="tab-count">{playlists.length}</span>}
            {key === 'friends' && <span className="tab-count">{mutualFriends.length}</span>}
          </button>
        ))}
      </div>

      <div className="profile-layout">
        <div className="main-col profile-main">
          {tab === 'uploads' && (
            <>
              <div className="section-head">
                <h2>{t('profile.uploadsOf', { name: user.name })}</h2>
              </div>
              {uploads.length === 0 ? (
                <div className="empty-box">
                  <Icon name="upload" size={28} />
                  <p>{t('profile.noUploads')}</p>
                  {isSelf && <a className="btn btn-primary" href="#/upload">{t('nav.upload')}</a>}
                </div>
              ) : (
                <div className="media-grid media-grid-4 profile-grid">
                  {uploads.map((item) => (
                    <MediaCard item={item} key={item.id} />
                  ))}
                </div>
              )}
            </>
          )}

          {tab === 'posts' && (
            <>
              <div className="section-head">
                <h2>{t('profile.postsOf', { name: user.name })}</h2>
              </div>
              {posts.length === 0 ? (
                <div className="empty-box">
                  <Icon name="message" size={28} />
                  <p>{t('profile.noPosts')}</p>
                </div>
              ) : (
                <div className="post-list">
                  {posts.map((post) => (
                    <PostItem post={post} key={post.id} />
                  ))}
                </div>
              )}
            </>
          )}

          {tab === 'playlists' && (
            <>
              <div className="section-head">
                <h2>{t('profile.tabs.playlists')} · {user.name} <span className="count-badge">{playlists.length}</span></h2>
                {isSelf && <a className="btn btn-pink btn-small" href="#/playlists"><Icon name="plus" size={12} /> {({ en: 'New playlist', ro: 'Playlist nou' })[state.locale]}</a>}
              </div>
              {playlists.length === 0 ? (
                <div className="empty-box">
                  <Icon name="list" size={28} />
                  <p>{isSelf
                    ? ({ en: 'You have no playlists yet. Create music playlists, video collections or image albums.', ro: 'Nu ai încă playlisturi. Creează playlisturi de muzică, colecții video sau albume de imagini.' })[state.locale]
                    : ({ en: 'This member has no public playlists yet.', ro: 'Acest membru nu are încă playlisturi publice.' })[state.locale]}</p>
                  {isSelf && <a className="btn btn-primary" href="#/playlists">{({ en: 'Create a playlist', ro: 'Creează un playlist' })[state.locale]}</a>}
                </div>
              ) : (
                <div className="playlist-grid profile-playlist-grid">
                  {playlists.map((playlist) => (
                    <article className="playlist-card" key={playlist.id}>
                      <a href={`#/playlist/${playlist.id}`} className="playlist-card-cover">
                        {playlist.coverUrl ? <img src={assetUrl(playlist.coverUrl)} alt="" loading="lazy" /> : <span className={`playlist-cover-fallback playlist-cover-${playlist.kind}`} aria-hidden="true">{playlist.kind === 'music' ? '🎵' : playlist.kind === 'video' ? '🎬' : '🖼️'}</span>}
                        <span className="playlist-kind-badge">{playlist.kind === 'music' ? '🎵' : playlist.kind === 'video' ? '🎬' : '🖼️'} {({ en: playlist.kind === 'music' ? 'Music' : playlist.kind === 'video' ? 'Video' : 'Images', ro: playlist.kind === 'music' ? 'Muzică' : playlist.kind === 'video' ? 'Video' : 'Imagini' })[state.locale]}</span>
                      </a>
                      <div className="playlist-card-body">
                        <div className="playlist-card-title-row">
                          <a href={`#/playlist/${playlist.id}`}><h3>{playlist.title}</h3></a>
                          <span className={`visibility-badge ${playlist.visibility}`}>{playlist.visibility === 'public' ? ({ en: 'Public', ro: 'Public' })[state.locale] : ({ en: 'Private', ro: 'Privat' })[state.locale]}</span>
                        </div>
                        {playlist.description && <p>{playlist.description}</p>}
                        <div className="playlist-card-meta">
                          <span>{playlist.items.length} {({ en: 'items', ro: 'elemente' })[state.locale]}</span><span>·</span>
                          <span>{({ en: 'Created', ro: 'Creat' })[state.locale]} {new Date(playlist.createdAt).toLocaleDateString(state.locale === 'ro' ? 'ro-RO' : 'en-GB')}</span>
                        </div>
                      </div>
                    </article>
                  ))}
                </div>
              )}
            </>
          )}

          {tab === 'about' && (
            <>
              <div className="section-head">
                <h2>{t('profile.aboutTitle', { name: user.name })}</h2>
              </div>
              <div className="profile-about">
                <p className="profile-about-bio">{L(user.bio)}</p>
                <dl className="profile-facts">
                  <div>
                    <dt>{t('profile.joined')}</dt>
                    <dd>{formatJoinDate(user.joined, state.locale)}</dd>
                  </div>
                  <div>
                    <dt>{t('upload.category')}</dt>
                    <dd>{user.location}</dd>
                  </div>
                  <div>
                    <dt>{t('profile.followers')}</dt>
                    <dd>{user.followers.length}</dd>
                  </div>
                  <div>
                    <dt>{t('profile.following')}</dt>
                    <dd>{user.following.length}</dd>
                  </div>
                </dl>
              </div>
            </>
          )}

          {tab === 'friends' && (
            <>
              <div className="section-head">
                <h2>{t('profile.tabs.friends')}</h2>
              </div>
              {mutualFriends.length === 0 ? (
                <div className="empty-box">
                  <Icon name="users" size={28} />
                  <p>{t('profile.friendsEmpty')}</p>
                </div>
              ) : (
                <div className="friend-grid">
                  {mutualFriends.map((friend) => (
                    <a className="friend-card" href={`#/profile/${friend.username}`} key={friend.id}>
                      <Avatar user={friend} size={46} />
                      <span>
                        <strong>{friend.name} {friend.vip && <VipBadge />}</strong>
                        <small>@{friend.username}</small>
                      </span>
                    </a>
                  ))}
                </div>
              )}
            </>
          )}
        </div>

        <aside className="sidebar profile-aside">
          <section className="side-box">
            <div className="side-box-head side-head-green">
              <h2>{t('profile.aboutTitle', { name: user.name.split(' ')[0] })}</h2>
            </div>
            <div className="profile-aside-body">
              <p>{L(user.bio)}</p>
              <ul className="profile-meta-list">
                <li><Icon name="home" size={13} /> {user.location}</li>
                <li><Icon name="clock" size={13} /> {t('profile.memberSince', { date: formatJoinDate(user.joined, state.locale) })}</li>
                <li><Icon name="upload" size={13} /> {uploads.length} {t('profile.uploads')}</li>
                <li><Icon name="users" size={13} /> {user.following.length} {t('profile.following')}</li>
              </ul>
            </div>
          </section>

          <section className="side-box">
            <div className="side-box-head side-head-pink">
              <h2>{t('members.title')}</h2>
            </div>
            <ul className="top-users profile-member-list">
              {state.users
                .filter((candidate) => candidate.id !== user.id)
                .sort((a, b) => b.followers.length - a.followers.length)
                .slice(0, 5)
                .map((candidate, index) => (
                  <li key={candidate.id}>
                    <span className="rank">{index + 1}</span>
                    <a className="top-user-avatar" href={`#/profile/${candidate.username}`} aria-label={candidate.name}>
                      <Avatar user={candidate} size={26} />
                    </a>
                    <a className="top-user-name" href={`#/profile/${candidate.username}`}>
                      {candidate.name}
                    </a>
                    {candidate.vip && <VipBadge />}
                  </li>
                ))}
            </ul>
            <div className="side-more">
              <a href="#/members">{t('members.title')} »</a>
            </div>
          </section>
        </aside>
      </div>
    </div>
  );
}
