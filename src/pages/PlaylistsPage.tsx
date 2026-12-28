import { useMemo, useState, type ChangeEvent, type FormEvent } from 'react';
import { apiRequest, assetUrl, type SessionPayload } from '../api';
import { formatJoinDate } from '../i18n';
import { navigate, useHashRoute } from '../router';
import { useStore } from '../store';
import type { MediaType, Playlist } from '../types';
import { Icon } from '../components/Icons';

function fileToDataUrl(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error('read'));
    reader.onload = () => resolve(String(reader.result));
    reader.readAsDataURL(file);
  });
}

function kindLabel(kind: MediaType, ro: boolean): string {
  if (kind === 'music') return ro ? 'Muzică' : 'Music';
  if (kind === 'video') return ro ? 'Video' : 'Video';
  return ro ? 'Imagini' : 'Images';
}

function PlaylistCover({ playlist, className = '' }: { playlist: Playlist; className?: string }) {
  if (playlist.coverUrl) return <img className={className} src={assetUrl(playlist.coverUrl)} alt="" loading="lazy" />;
  const emoji = playlist.kind === 'music' ? '🎵' : playlist.kind === 'video' ? '🎬' : '🖼️';
  return <span className={`playlist-cover-fallback playlist-cover-${playlist.kind} ${className}`} aria-hidden="true">{emoji}</span>;
}

export function PlaylistsPage() {
  const { state, currentUser, L, t, locale, openAuth, showToast, refresh, playPlaylist } = useStore();
  const route = useHashRoute();
  const tx = (en: string, ro: string) => (locale === 'en' ? en : ro);
  const addMediaId = route.query.get('add') ?? '';
  const addMedia = addMediaId ? state.media.find((item) => item.id === addMediaId) ?? null : null;
  const requestedKind = route.query.get('createKind') as MediaType | null;

  const [kindFilter, setKindFilter] = useState<'all' | MediaType>('all');
  const [scope, setScope] = useState<'all' | 'mine' | 'following'>('all');
  const [formOpen, setFormOpen] = useState(Boolean(requestedKind));
  const [kind, setKind] = useState<MediaType>(requestedKind === 'video' || requestedKind === 'image' ? requestedKind : addMedia?.type === 'video' || addMedia?.type === 'image' ? addMedia.type : 'music');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [visibility, setVisibility] = useState<'public' | 'private'>('private');
  const [coverBase64, setCoverBase64] = useState('');
  const [busy, setBusy] = useState(false);

  const playlists = useMemo(() => {
    let list = [...(state.playlists ?? [])];
    if (kindFilter !== 'all') list = list.filter((item) => item.kind === kindFilter);
    if (scope === 'mine' && currentUser) list = list.filter((item) => item.userId === currentUser.id);
    if (scope === 'following') list = list.filter((item) => item.isFollowing);
    return list.sort((a, b) => Number(b.isFollowing) - Number(a.isFollowing) || new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime());
  }, [state.playlists, kindFilter, scope, currentUser]);

  const pickCover = async (file: File | undefined) => {
    if (!file) return;
    if (!file.type.startsWith('image/')) { showToast(tx('Choose an image file for the cover.', 'Alege un fișier imagine pentru copertă.')); return; }
    try { setCoverBase64(await fileToDataUrl(file)); } catch { showToast(tx('The cover could not be read.', 'Coperta nu a putut fi citită.')); }
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (!currentUser) { openAuth('login'); return; }
    if (!title.trim()) { showToast(tx('Write a playlist name first.', 'Scrie mai întâi un nume pentru playlist.')); return; }
    setBusy(true);
    try {
      const created = await apiRequest<SessionPayload>('/playlists', {
        method: 'POST',
        body: { kind, title: title.trim(), description: description.trim(), visibility, coverBase64: coverBase64 || undefined, coverMime: 'image/jpeg' },
      });
      const createdId = created.createdId;
      if (addMedia && createdId) {
        await apiRequest(`/playlists/${createdId}/items`, { method: 'POST', body: { mediaId: addMedia.id } });
      }
      await refresh();
      setTitle(''); setDescription(''); setCoverBase64(''); setFormOpen(false);
      showToast(tx('Playlist saved on TRILORA.', 'Playlist salvat pe TRILORA.'));
      if (addMedia) navigate(`/playlist/${createdId ?? ''}`);
    } catch (error) {
      showToast(error instanceof Error ? error.message : tx('The playlist could not be saved.', 'Playlistul nu a putut fi salvat.'));
      await refresh();
    }
    setBusy(false);
  };

  return (
    <div className="sheet playlists-sheet">
      <div className="playlists-hero">
        <div>
          <div className="breadcrumb"><a href="#/music">{t('nav.music')}</a><span aria-hidden="true">/</span><span>Playlists</span></div>
          <h1>{tx('Playlists and collections', 'Playlist-uri și colecții')}</h1>
          <p>{tx('Organize music, videos and images. Public playlists appear on your profile; private playlists stay only for you.', 'Organizează muzică, video-uri și imagini. Playlisturile publice apar pe profil; cele private rămân doar pentru tine.')}</p>
        </div>
        <span className="playlists-hero-icon" aria-hidden="true">📚</span>
      </div>

      {addMedia && (
        <div className="inline-notice"><Icon name="info" size={14} /> {tx(`Choose a ${kindLabel(addMedia.type, false)} playlist for “${L(addMedia.title)}”, or create a new one.`, `Alege un playlist ${kindLabel(addMedia.type, true)} pentru „${L(addMedia.title)}” sau creează unul nou.`)}</div>
      )}

      <div className="playlists-toolbar">
        <div className="pill-tabs">
          {(['all', 'music', 'video', 'image'] as const).map((key) => (
            <button type="button" key={key} className={`pill-tab ${kindFilter === key ? 'active' : ''}`} onClick={() => setKindFilter(key)}>{key === 'all' ? tx('All', 'Toate') : kindLabel(key, locale === 'ro')}</button>
          ))}
        </div>
        <div className="pill-tabs">
          {currentUser && <button type="button" className={`pill-tab ${scope === 'mine' ? 'active' : ''}`} onClick={() => setScope('mine')}>{tx('My playlists', 'Playlisturile mele')}</button>}
          <button type="button" className={`pill-tab ${scope === 'following' ? 'active' : ''}`} onClick={() => setScope('following')}>{tx('Following', 'Urmărite')}</button>
          <button type="button" className={`pill-tab ${scope === 'all' ? 'active' : ''}`} onClick={() => setScope('all')}>{tx('Public', 'Publice')}</button>
        </div>
        {currentUser ? (
          <button type="button" className="btn btn-pink btn-small" onClick={() => setFormOpen((prev) => !prev)}><Icon name={formOpen ? 'close' : 'plus'} size={12} /> {formOpen ? tx('Close form', 'Închide formularul') : tx('New playlist', 'Playlist nou')}</button>
        ) : (
          <button type="button" className="btn btn-primary btn-small" onClick={() => openAuth('login')}><Icon name="lock" size={12} /> {tx('Sign in to create', 'Autentifică-te pentru a crea')}</button>
        )}
      </div>

      {formOpen && currentUser && (
        <form className="playlist-form" onSubmit={submit}>
          <h2>{tx('Create playlist', 'Creează playlist')}{addMedia ? ` · ${kindLabel(addMedia.type, locale === 'ro')}` : ''}</h2>
          <div className="form-row-2">
            <div className="form-field">
              <label htmlFor="pl-title">{tx('Name', 'Nume')}</label>
              <input id="pl-title" value={title} onChange={(event) => setTitle(event.target.value)} maxLength={120} required placeholder={tx('My favourite tracks', 'Piesele mele preferate')} />
            </div>
            <div className="form-field">
              <label htmlFor="pl-kind">{tx('Type', 'Tip')}</label>
              <select id="pl-kind" value={kind} onChange={(event) => setKind(event.target.value as MediaType)}>
                <option value="music">{tx('Music playlist', 'Playlist muzică')}</option>
                <option value="video">{tx('Video collection', 'Colecție video')}</option>
                <option value="image">{tx('Image album', 'Album imagini')}</option>
              </select>
            </div>
          </div>
          <div className="form-field">
            <label htmlFor="pl-desc">{tx('Description', 'Descriere')}</label>
            <textarea id="pl-desc" value={description} onChange={(event) => setDescription(event.target.value)} rows={2} maxLength={1000} placeholder={tx('What is this playlist about?', 'Despre ce este acest playlist?')} />
          </div>
          <div className="form-row-2">
            <div className="form-field">
              <label htmlFor="pl-vis">{tx('Visibility', 'Vizibilitate')}</label>
              <select id="pl-vis" value={visibility} onChange={(event) => setVisibility(event.target.value as 'public' | 'private')}>
                <option value="private">{tx('Private — only me', 'Privat — doar eu')}</option>
                <option value="public">{tx('Public — shown on my profile', 'Public — afișat pe profilul meu')}</option>
              </select>
            </div>
            <div className="form-field">
              <label htmlFor="pl-cover">{tx('Cover image (optional)', 'Imagine copertă (opțional)')}</label>
              <input id="pl-cover" type="file" accept="image/*" onChange={(event: ChangeEvent<HTMLInputElement>) => { void pickCover(event.target.files?.[0]); event.target.value = ''; }} />
            </div>
          </div>
          {addMedia && addMedia.type !== kind && <p className="form-error">{tx('The selected item type does not match this playlist type.', 'Tipul elementului ales nu corespunde tipului playlistului.')}</p>}
          <div className="playlist-form-actions">
            <button type="submit" className="btn btn-pink btn-small" disabled={busy || (Boolean(addMedia) && addMedia?.type !== kind)}><Icon name="check" size={12} /> {busy ? tx('Saving…', 'Se salvează…') : tx('Save playlist', 'Salvează playlistul')}</button>
            <span className="form-hint">{tx('Saved to your TRILORA account and synced to all devices.', 'Salvat în contul tău TRILORA și sincronizat pe toate dispozitivele.')}</span>
          </div>
        </form>
      )}

      {playlists.length === 0 ? (
        <div className="empty-box">
          <Icon name="list" size={28} />
          <p>{scope === 'mine' ? tx('You have no playlists yet. Create your first one.', 'Nu ai încă playlisturi. Creează primul.') : tx('No public playlists here yet.', 'Încă nu există playlisturi publice aici.')}</p>
        </div>
      ) : (
        <div className="playlist-grid">
          {playlists.map((playlist) => {
            const owner = state.users.find((user) => user.id === playlist.userId);
            const coverMedia = playlist.items.map((item) => state.media.find((media) => media.id === item.mediaId)).find((media) => media && (media.thumb || media.fileUrl));
            return (
              <article className="playlist-card" key={playlist.id}>
                <a href={`#/playlist/${playlist.id}`} className="playlist-card-cover">
                  {playlist.coverUrl || !coverMedia ? <PlaylistCover playlist={playlist} /> : <img src={assetUrl(coverMedia.thumb || coverMedia.fileUrl)} alt="" loading="lazy" />}
                  <span className="playlist-kind-badge">{playlist.kind === 'music' ? '🎵' : playlist.kind === 'video' ? '🎬' : '🖼️'} {kindLabel(playlist.kind, locale === 'ro')}</span>
                </a>
                <div className="playlist-card-body">
                  <div className="playlist-card-title-row">
                    <a href={`#/playlist/${playlist.id}`}><h3>{playlist.title}</h3></a>
                    <span className={`visibility-badge ${playlist.visibility}`}>{playlist.visibility === 'public' ? tx('Public', 'Public') : tx('Private', 'Privat')}</span>
                  </div>
                  {playlist.description && <p>{playlist.description}</p>}
                  <div className="playlist-card-meta">
                    <span>{playlist.items.length} {tx('items', 'elemente')}</span>
                    <span>·</span>
                    <span>{playlist.followerCount} {tx('followers', 'urmăritori')}</span>
                    <span>·</span>
                    <span>{formatJoinDate(playlist.createdAt, locale)}</span>
                  </div>
                  <div className="playlist-card-foot">
                    {owner && <a href={`#/profile/${owner.username}`} className="playlist-owner">by {owner.name}</a>}
                    {playlist.kind === 'music' && playlist.items.length > 0 && (
                      <button type="button" className="btn btn-ghost btn-small" onClick={() => playPlaylist(playlist.items.map((item) => item.mediaId))}><Icon name="play" size={11} /> {tx('Play all', 'Redă tot')}</button>
                    )}
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </div>
  );
}

export function PlaylistDetailPage({ id }: { id: string }) {
  const { state, currentUser, L, locale, runAction, showToast, playPlaylist, playMedia } = useStore();
  const tx = (en: string, ro: string) => (locale === 'en' ? en : ro);
  const playlist = (state.playlists ?? []).find((item) => item.id === id) ?? null;
  const [editing, setEditing] = useState(false);
  const [title, setTitle] = useState(playlist?.title ?? '');
  const [description, setDescription] = useState(playlist?.description ?? '');
  const [visibility, setVisibility] = useState<'public' | 'private'>(playlist?.visibility ?? 'private');
  const [coverBase64, setCoverBase64] = useState('');

  if (!playlist) {
    return (
      <div className="sheet"><div className="empty-box not-found-box">
        <span className="empty-icon"><Icon name="lock" size={34} /></span>
        <h1>{tx('Playlist not found', 'Playlistul nu a fost găsit')}</h1>
        <p>{tx('It does not exist, or it is private.', 'Nu există sau este privat.')}</p>
        <a href="#/playlists" className="btn btn-primary"><Icon name="arrowLeft" size={13} /> {tx('All playlists', 'Toate playlisturile')}</a>
      </div></div>
    );
  }

  const owner = state.users.find((user) => user.id === playlist.userId);
  const isOwner = currentUser?.id === playlist.userId;
  const sortedItems = [...playlist.items].sort((a, b) => a.position - b.position);
  const mediaItems = sortedItems.map((item) => ({ item, media: state.media.find((media) => media.id === item.mediaId) })).filter((entry) => entry.media);
  const playableIds = mediaItems.map((entry) => entry.media!.id).filter((mediaId) => state.media.find((media) => media.id === mediaId)?.type !== 'image');
  const setting = (state.playlistSettings ?? []).find((entry) => entry.playlistId === playlist.id);
  const shuffleOn = Boolean(setting?.shuffleEnabled);

  const saveEdit = async (event: FormEvent) => {
    event.preventDefault();
    const ok = await runAction(`/playlists/${playlist.id}`, {
      method: 'PATCH',
      body: { title: title.trim(), description: description.trim(), visibility, ...(coverBase64 ? { coverBase64, coverMime: 'image/jpeg' } : {}) },
    });
    if (ok) { setEditing(false); setCoverBase64(''); showToast(tx('Playlist updated.', 'Playlist actualizat.')); }
  };

  const remove = async () => {
    if (!window.confirm(tx(`Delete “${playlist.title}” and its item list? The uploaded media stays on TRILORA.`, `Ștergi „${playlist.title}” și lista ei? Fișierele încărcate rămân pe TRILORA.`))) return;
    const ok = await runAction(`/playlists/${playlist.id}`, { method: 'DELETE' });
    if (ok) { showToast(tx('Playlist deleted.', 'Playlist șters.')); navigate('/playlists'); }
  };

  const move = async (mediaId: string, direction: -1 | 1) => {
    const ids = sortedItems.map((entry) => entry.mediaId);
    const index = ids.indexOf(mediaId);
    const next = index + direction;
    if (index < 0 || next < 0 || next >= ids.length) return;
    [ids[index], ids[next]] = [ids[next], ids[index]];
    await runAction(`/playlists/${playlist.id}/reorder`, { method: 'POST', body: { mediaIds: ids } });
  };

  const share = async () => {
    try { await navigator.clipboard.writeText(window.location.href); showToast(tx('Playlist link copied.', 'Linkul playlistului a fost copiat.')); } catch { showToast(window.location.href); }
  };

  return (
    <div className="sheet playlist-detail-sheet">
      <div className="breadcrumb"><a href="#/playlists">Playlists</a><span aria-hidden="true">/</span><span>{playlist.title}</span></div>
      <div className="playlist-detail-head">
        <div className="playlist-detail-cover"><PlaylistCover playlist={playlist} /></div>
        <div className="playlist-detail-info">
          <span className="radio-kicker">{kindLabel(playlist.kind, locale === 'ro')} · {playlist.visibility === 'public' ? tx('PUBLIC', 'PUBLIC') : tx('PRIVATE', 'PRIVAT')}</span>
          <h1>{playlist.title}</h1>
          {owner && <a href={`#/profile/${owner.username}`} className="playlist-owner">by {owner.name}</a>}
          {playlist.description && <p>{playlist.description}</p>}
          <div className="playlist-card-meta">
            <span>{mediaItems.length} {tx('items', 'elemente')}</span><span>·</span><span>{playlist.followerCount} {tx('followers', 'urmăritori')}</span><span>·</span><span>{tx('Created', 'Creat')} {formatJoinDate(playlist.createdAt, locale)}</span>
          </div>
          <div className="playlist-detail-actions">
            {playlist.kind === 'music' && playableIds.length > 0 && (
              <>
                <button type="button" className="btn btn-primary btn-small" onClick={() => playPlaylist(playableIds)}><Icon name="play" size={12} /> {tx('Play all', 'Redă tot')}</button>
                <button type="button" className="btn btn-ghost btn-small" onClick={() => { playPlaylist(playableIds, true); if (isOwner) void runAction(`/playlists/${playlist.id}/settings`, { method: 'POST', body: { shuffle: true, pinned: playlist.id === state.playlistSettings?.find((entry) => entry.pinned)?.playlistId } }); }}><Icon name="shuffle" size={12} /> {tx('Shuffle', 'Aleatoriu')}{shuffleOn ? ' ✓' : ''}</button>
              </>
            )}
            {!isOwner && currentUser && (
              <button type="button" className={`btn btn-small ${playlist.isFollowing ? 'btn-ghost' : 'btn-primary'}`} onClick={() => { void runAction(`/playlists/${playlist.id}/follow`); }}><Icon name={playlist.isFollowing ? 'check' : 'plus'} size={12} /> {playlist.isFollowing ? tx('Following', 'Urmărești') : tx('Follow', 'Urmărește')}</button>
            )}
            <button type="button" className="btn btn-ghost btn-small" onClick={() => { void share(); }}><Icon name="share" size={12} /> {tx('Share', 'Distribuie')}</button>
            {isOwner && <button type="button" className="btn btn-ghost btn-small" onClick={() => setEditing((prev) => !prev)}><Icon name="edit" size={12} /> {editing ? tx('Cancel', 'Anulează') : tx('Edit', 'Editează')}</button>}
            {isOwner && <button type="button" className="btn btn-ghost btn-small danger-link" onClick={() => { void remove(); }}><Icon name="trash" size={12} /> {tx('Delete', 'Șterge')}</button>}
          </div>
        </div>
      </div>

      {editing && isOwner && (
        <form className="playlist-form playlist-edit-form" onSubmit={saveEdit}>
          <h2>{tx('Edit playlist', 'Editează playlistul')}</h2>
          <div className="form-row-2">
            <div className="form-field"><label htmlFor="edit-pl-title">{tx('Name', 'Nume')}</label><input id="edit-pl-title" value={title} onChange={(event) => setTitle(event.target.value)} maxLength={120} required /></div>
            <div className="form-field"><label htmlFor="edit-pl-vis">{tx('Visibility', 'Vizibilitate')}</label><select id="edit-pl-vis" value={visibility} onChange={(event) => setVisibility(event.target.value as 'public' | 'private')}><option value="private">{tx('Private', 'Privat')}</option><option value="public">{tx('Public', 'Public')}</option></select></div>
          </div>
          <div className="form-field"><label htmlFor="edit-pl-desc">{tx('Description', 'Descriere')}</label><textarea id="edit-pl-desc" value={description} onChange={(event) => setDescription(event.target.value)} rows={2} maxLength={1000} /></div>
          <div className="form-field"><label htmlFor="edit-pl-cover">{tx('Replace cover (optional)', 'Înlocuiește coperta (opțional)')}</label><input id="edit-pl-cover" type="file" accept="image/*" onChange={async (event) => { const file = event.target.files?.[0]; event.target.value = ''; if (file) { try { setCoverBase64(await fileToDataUrl(file)); } catch { showToast(tx('The cover could not be read.', 'Coperta nu a putut fi citită.')); } } }} /></div>
          <button type="submit" className="btn btn-pink btn-small"><Icon name="check" size={12} /> {tx('Save changes', 'Salvează modificările')}</button>
        </form>
      )}

      <div className="section-head"><h2>{tx('Contents', 'Conținut')} <span className="count-badge">{mediaItems.length}</span></h2></div>
      {mediaItems.length === 0 ? (
        <div className="empty-box"><Icon name="list" size={28} /><p>{tx('This playlist is empty. Open an item and use “Add to playlist”.', 'Acest playlist este gol. Deschide un element și folosește „Adaugă în playlist”.')}</p><a href={playlist.kind === 'video' ? '#/video' : playlist.kind === 'image' ? '#/images' : '#/music'} className="btn btn-primary btn-small">{tx('Browse media', 'Răsfoiește media')}</a></div>
      ) : (
        <div className="playlist-items">
          {mediaItems.map(({ item, media }, index) => (
            <div className="playlist-item-row" key={item.mediaId}>
              <span className="playlist-item-num">{index + 1}</span>
              <a href={`#/media/${media!.id}`} className="playlist-item-main">
                <span className="playlist-item-thumb"><img src={assetUrl(media!.thumb || '/images/mp3-thumbnail.jpg')} alt="" loading="lazy" /></span>
                <span><strong>{L(media!.title)}</strong><small>{media!.type} · {L(media!.description) || media!.category}</small></span>
              </a>
              {playlist.kind === 'music' && <button type="button" className="btn btn-ghost btn-small" onClick={() => playMedia(media!.id)}><Icon name="play" size={11} /> {tx('Play', 'Redă')}</button>}
              {isOwner && (
                <span className="playlist-item-admin">
                  <button type="button" className="ql-btn" disabled={index === 0} onClick={() => { void move(item.mediaId, -1); }} title={tx('Move up', 'Mută sus')}>↑</button>
                  <button type="button" className="ql-btn" disabled={index === mediaItems.length - 1} onClick={() => { void move(item.mediaId, 1); }} title={tx('Move down', 'Mută jos')}>↓</button>
                  <button type="button" className="ql-btn" onClick={() => { void runAction(`/playlists/${playlist.id}/items/${item.mediaId}`, { method: 'DELETE' }); }} title={tx('Remove from playlist', 'Scoate din playlist')}><Icon name="trash" size={12} /></button>
                </span>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
