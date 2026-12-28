import { useEffect, useMemo, useRef, useState } from 'react';
import { assetUrl } from '../api';
import { formatClock } from '../i18n';
import { useStore } from '../store';
import type { RadioStation } from '../types';
import { Icon } from '../components/Icons';

const GENRE_ICON: Record<string, string> = {
  pop: '🎤', rock: '🎸', electronic: '🎛️', house: '🪩', techno: '🔊', trance: '✨', 'hip-hop': '🎧',
  rap: '🎙️', trap: '🔥', jazz: '🎷', blues: '🎸', classical: '🎻', 'lo-fi': '☕', ambient: '☁️',
  'romanian-pop': '🇷🇴', manele: '💃', 'muzica-populara-romaneasca': '🍃', balkan: '🎺', retrowave: '🌅',
};

function stationEmoji(station: RadioStation): string {
  return GENRE_ICON[station.genreSlug ?? ''] ?? '📻';
}

export function RadioPage() {
  const { state, currentUser, L, t, locale, runAction, showToast, openAuth } = useStore();
  const tx = (en: string, ro: string) => (locale === 'en' ? en : ro);
  const stations = useMemo(() => (state.radioStations ?? []).filter((station) => station.active), [state.radioStations]);
  const [selectedSlug, setSelectedSlug] = useState('');
  const [trackIndex, setTrackIndex] = useState(0);
  const [playing, setPlaying] = useState(false);
  const [shuffle, setShuffle] = useState(false);
  const [volume, setVolume] = useState(0.8);
  const [progress, setProgress] = useState(0);
  const [duration, setDuration] = useState(0);
  const [audioError, setAudioError] = useState('');
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const loadedKey = useRef('');

  const station = stations.find((entry) => entry.slug === selectedSlug) ?? stations[0] ?? null;
  const tracks = station?.tracks ?? [];
  const safeIndex = tracks.length ? Math.min(trackIndex, tracks.length - 1) : 0;
  const track = tracks[safeIndex] ?? null;
  const genre = (state.genres ?? []).find((entry) => entry.slug === station?.genreSlug) ?? null;
  const favorite = Boolean(station && (state.favorites ?? []).some((fav) => fav.entityType === 'station' && fav.entityId === station.id));
  const trackKey = track ? `${track.id}:${track.audioUrl}` : '';

  useEffect(() => {
    const audio = new Audio();
    audio.preload = 'metadata';
    audioRef.current = audio;
    const onTime = () => { setProgress(audio.currentTime || 0); };
    const onMeta = () => { setDuration(Number.isFinite(audio.duration) ? audio.duration : 0); };
    const onEnded = () => {
      setTrackIndex((prev) => {
        if (!tracks.length) return prev;
        if (shuffle && tracks.length > 1) {
          let next = prev;
          while (next === prev) next = Math.floor(Math.random() * tracks.length);
          return next;
        }
        return (prev + 1) % tracks.length;
      });
      setPlaying(true);
    };
    const onError = () => { if (audio.getAttribute('src')) { setPlaying(false); setAudioError(tx('This track cannot be played. Check the audio file.', 'Această piesă nu poate fi redată. Verifică fișierul audio.')); } };
    audio.addEventListener('timeupdate', onTime);
    audio.addEventListener('loadedmetadata', onMeta);
    audio.addEventListener('ended', onEnded);
    audio.addEventListener('error', onError);
    return () => {
      audio.removeEventListener('timeupdate', onTime);
      audio.removeEventListener('loadedmetadata', onMeta);
      audio.removeEventListener('ended', onEnded);
      audio.removeEventListener('error', onError);
      audio.pause();
      audio.removeAttribute('src');
      audio.load();
      audioRef.current = null;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tracks.length, shuffle, locale]);

  useEffect(() => {
    const audio = audioRef.current;
    if (!audio) return;
    if (!trackKey) {
      audio.pause();
      if (loadedKey.current) { audio.removeAttribute('src'); audio.load(); loadedKey.current = ''; }
      return;
    }
    if (loadedKey.current !== trackKey) {
      loadedKey.current = trackKey;
      setProgress(0);
      setDuration(track?.duration ?? 0);
      setAudioError('');
      audio.src = assetUrl(track?.audioUrl ?? '');
      audio.load();
    }
    audio.volume = volume;
    audio.loop = !shuffle && tracks.length === 1;
    if (playing) {
      const started = audio.play();
      if (started && typeof started.catch === 'function') started.catch(() => setPlaying(false));
    } else {
      audio.pause();
    }
  }, [trackKey, playing, volume, shuffle, tracks.length, track?.duration, track?.audioUrl]);

  const selectStation = (slug: string) => {
    if (slug === station?.slug) return;
    setSelectedSlug(slug);
    setTrackIndex(0);
    setPlaying(false);
    setProgress(0);
    setDuration(0);
  };

  const chooseTrack = (index: number) => { setTrackIndex(index); setPlaying(true); };
  const nextTrack = () => {
    if (!tracks.length) return;
    if (shuffle && tracks.length > 1) {
      let next = safeIndex;
      while (next === safeIndex) next = Math.floor(Math.random() * tracks.length);
      setTrackIndex(next);
    } else setTrackIndex((safeIndex + 1) % tracks.length);
    setPlaying(true);
  };
  const prevTrack = () => {
    if (!tracks.length) return;
    if (progress > 3) {
      const audio = audioRef.current;
      if (audio) { try { audio.currentTime = 0; } catch { /* ignore */ } }
      setProgress(0);
      return;
    }
    setTrackIndex((safeIndex - 1 + tracks.length) % tracks.length);
    setPlaying(true);
  };
  const togglePlay = () => {
    if (!track) {
      showToast(tx('This station has no playable tracks yet. Upload licensed music in this genre first.', 'Această stație nu are încă piste redabile. Încarcă mai întâi muzică autorizată în acest gen.'));
      return;
    }
    setPlaying((prev) => !prev);
  };
  const toggleFavorite = async () => {
    if (!currentUser) { openAuth('login'); return; }
    if (!station) return;
    await runAction('/favorites', { method: 'POST', body: { entityType: 'station', entityId: station.id } });
  };
  const seek = (seconds: number) => {
    const audio = audioRef.current;
    if (audio && track) { try { audio.currentTime = seconds; setProgress(seconds); } catch { /* ignore */ } }
  };
  const percent = duration > 0 ? Math.min(100, (progress / duration) * 100) : 0;

  return (
    <div className="sheet radio-sheet">
      <div className="radio-hero">
        <div>
          <div className="breadcrumb"><a href="#/music">{t('nav.music')}</a><span aria-hidden="true">/</span><span>Radio</span></div>
          <h1>{tx('TRILORA Radio', 'TRILORA Radio')}</h1>
          <p>{tx('Stations built from music uploaded to TRILORA by its owners. No copied streams and no unlicensed music.', 'Stații construite din muzica încărcată pe TRILORA de proprietarii ei. Fără stream-uri copiate și fără muzică fără licență.')}</p>
        </div>
        <span className="radio-hero-emoji" aria-hidden="true">📻</span>
      </div>

      {stations.length === 0 ? (
        <div className="empty-box"><Icon name="info" size={28} /><p>{tx('No radio stations are available yet.', 'Încă nu există stații radio.')}</p></div>
      ) : (
        <div className="radio-layout">
          <aside className="radio-stations" aria-label={tx('Radio stations', 'Stații radio')}>
            <h2>{tx('Stations', 'Stații')} <span className="tab-count">{stations.length}</span></h2>
            <div className="radio-station-list">
              {stations.map((entry) => {
                const active = entry.slug === station?.slug;
                const fav = (state.favorites ?? []).some((item) => item.entityType === 'station' && item.entityId === entry.id);
                return (
                  <button type="button" key={entry.id} className={`radio-station-card ${active ? 'active' : ''}`} onClick={() => selectStation(entry.slug)}>
                    <span className="radio-station-art">{stationEmoji(entry)}</span>
                    <span className="radio-station-copy">
                      <strong>{L(entry.name)}</strong>
                      <small>{entry.tracks.length ? tx(`${entry.tracks.length} tracks`, `${entry.tracks.length} piste`) : tx('No tracks yet', 'Încă fără piste')}</small>
                    </span>
                    {fav && <span className="radio-fav-dot" title={tx('Favorite', 'Favorită')}>♥</span>}
                  </button>
                );
              })}
            </div>
          </aside>

          <div className="radio-main">
            {station && (
              <>
                <div className="radio-player-card">
                  <div className={`radio-art radio-art-${(station.genreSlug ?? 'other').replace(/[^a-z0-9-]/g, '')}`}>
                    {station.artworkUrl ? <img src={assetUrl(station.artworkUrl)} alt={L(station.name)} /> : <span aria-hidden="true">{stationEmoji(station)}</span>}
                    <i className="radio-onair">{playing ? '● ON AIR' : 'RADIO'}</i>
                  </div>
                  <div className="radio-info">
                    <span className="radio-kicker">{tx('STATION', 'STAȚIE')} · {genre ? L(genre.name) : tx('Mixed', 'Divers')}</span>
                    <h2>{L(station.name)}</h2>
                    <p className="radio-desc">{L(station.description)}</p>
                    {track ? (
                      <div className="radio-track-now">
                        <span className="radio-track-label">{tx('NOW PLAYING', 'ACUM SE REDĂ')}</span>
                        <strong>{track.title}</strong>
                        <span>{track.artist}{track.album ? ` · ${track.album}` : ''}</span>
                      </div>
                    ) : (
                      <div className="radio-empty"><strong>{tx('No playable tracks yet', 'Încă nu există piste redabile')}</strong><span>{tx('Upload your own music in this genre, or ask an administrator to add licensed tracks.', 'Încarcă muzica ta în acest gen sau cere unui administrator să adauge piste licențiate.')}</span></div>
                    )}
                    {audioError && <p className="form-error" role="alert">{audioError}</p>}
                    <div className="radio-progress-row">
                      <span>{formatClock(progress)}</span>
                      <input type="range" className="pc-range" aria-label={tx('Track position', 'Poziția piesei')} min={0} max={Math.max(1, Math.round(duration || track?.duration || 0))} step={1} value={Math.round(progress)} onChange={(event) => seek(Number(event.target.value))} disabled={!track} style={{ ['--fill' as string]: `${percent}%` }} />
                      <span>{formatClock(duration || track?.duration || 0)}</span>
                    </div>
                    <div className="radio-controls">
                      <button type="button" className={`radio-ctrl ${shuffle ? 'active' : ''}`} onClick={() => setShuffle((prev) => !prev)} title={tx('Shuffle', 'Aleatoriu')} aria-pressed={shuffle}><Icon name="shuffle" size={15} /></button>
                      <button type="button" className="radio-ctrl" onClick={prevTrack} disabled={!tracks.length} title={tx('Previous', 'Anterioară')}><Icon name="skipBack" size={17} /></button>
                      <button type="button" className="radio-play" onClick={togglePlay} aria-label={playing ? t('media.pause') : t('media.play')}><Icon name={playing ? 'pause' : 'play'} size={20} /></button>
                      <button type="button" className="radio-ctrl" onClick={nextTrack} disabled={!tracks.length} title={tx('Next', 'Următoarea')}><Icon name="skipForward" size={17} /></button>
                      <button type="button" className={`radio-ctrl radio-fav ${favorite ? 'active' : ''}`} onClick={() => { void toggleFavorite(); }} title={favorite ? tx('Remove favorite', 'Scoate din favorite') : tx('Favorite station', 'Stație favorită')} aria-pressed={favorite}><Icon name="heart" size={16} filled={favorite} /></button>
                      <label className="radio-volume"><Icon name="volume" size={14} /><input type="range" min={0} max={1} step={0.05} value={volume} onChange={(event) => setVolume(Number(event.target.value))} aria-label={tx('Volume', 'Volum')} /></label>
                    </div>
                  </div>
                </div>

                <section className="radio-upcoming">
                  <div className="section-head"><h2>{tx('Station queue', 'Lista stației')} <span className="count-badge">{tracks.length}</span></h2></div>
                  {tracks.length === 0 ? (
                    <div className="empty-box small-empty"><p>{tx('No tracks are assigned to this station yet.', 'Încă nu sunt piste atribuite acestei stații.')}</p><a href="#/upload" className="btn btn-primary btn-small"><Icon name="upload" size={12} /> {t('nav.upload')}</a></div>
                  ) : (
                    <div className="radio-track-list">
                      {tracks.map((entry, index) => (
                        <button type="button" key={`${entry.id}-${index}`} className={`radio-track-row ${index === safeIndex ? 'active' : ''}`} onClick={() => chooseTrack(index)}>
                          <span className="radio-track-num">{index === safeIndex && playing ? '▶' : index + 1}</span>
                          <span className="radio-track-thumb"><img src={assetUrl(entry.artworkUrl || '/images/mp3-thumbnail.jpg')} alt="" loading="lazy" /></span>
                          <span className="radio-track-meta"><strong>{entry.title}</strong><small>{entry.artist}{entry.album ? ` · ${entry.album}` : ''}</small></span>
                          <span className="radio-track-time">{formatClock(entry.duration)}</span>
                        </button>
                      ))}
                    </div>
                  )}
                </section>
              </>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
