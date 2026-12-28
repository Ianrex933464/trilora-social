import { useEffect, useRef, useState, type FormEvent } from 'react';
import { gatewayMusic } from '../api';
import { useStore } from '../store';
import type { Locale, ProfileMusic, User } from '../types';
import { Icon } from './Icons';

// Free 30-second previews. A member picks a Spotify or Deezer track; TRILORA
// stores the track identity and plays the public 30-second preview that Deezer
// publishes for every track. No subscription and no account are needed, and the
// full song opens in the Spotify or Deezer app.
function usePreviewAudio() {
  const ref = useRef<HTMLAudioElement | null>(null);
  useEffect(() => {
    return () => {
      if (ref.current) {
        try {
          ref.current.pause();
          ref.current.src = '';
        } catch {
          // ignore
        }
      }
      ref.current = null;
    };
  }, []);
  return ref;
}

// Small player shown on a profile. It starts automatically when the profile
// opens (browsers may block autoplay; the Play button then starts the preview).
export function ProfileSong({ user }: { user: User }) {
  const { locale } = useStore();
  const music = user.profileMusic ?? null;
  const [state, setState] = useState<'loading' | 'playing' | 'paused' | 'blocked' | 'error'>('loading');
  const [progress, setProgress] = useState(0);
  const audioRef = usePreviewAudio();
  const musicKey = music ? `${user.id}|${music.deezerId ?? ''}|${music.url}|${music.title}` : '';

  useEffect(() => {
    if (!music) return;
    let active = true;
    let audio: HTMLAudioElement | null = null;
    setState('loading');
    setProgress(0);
    gatewayMusic(music.deezerId ? { id: music.deezerId } : { url: music.url })
      .then((result) => {
        if (!active) return;
        const url = result.track?.previewUrl || '';
        if (!url) {
          setState('error');
          return;
        }
        audio = new Audio(url);
        audio.volume = 0.85;
        audio.preload = 'auto';
        audio.addEventListener('timeupdate', () => {
          const duration = audio && audio.duration ? audio.duration : 30;
          setProgress(Math.min(100, ((audio ? audio.currentTime : 0) / duration) * 100));
        });
        audio.addEventListener('ended', () => {
          setProgress(0);
          setState('paused');
        });
        audio.addEventListener('error', () => {
          if (active) setState('error');
        });
        audioRef.current = audio;
        audio
          .play()
          .then(() => {
            if (active) setState('playing');
          })
          .catch(() => {
            if (active) setState('blocked');
          });
      })
      .catch(() => {
        if (active) setState('error');
      });
    return () => {
      active = false;
      if (audio) {
        try {
          audio.pause();
          audio.src = '';
        } catch {
          // ignore
        }
      }
      if (audioRef.current === audio) audioRef.current = null;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [musicKey]);

  if (!music) return null;

  const toggle = () => {
    const audio = audioRef.current;
    if (!audio) {
      if (state === 'error' || state === 'blocked') {
        // The browser blocked autoplay or the URL expired: ask the gateway again.
        setState('loading');
        gatewayMusic(music.deezerId ? { id: music.deezerId } : { url: music.url })
          .then((result) => {
            const url = result.track?.previewUrl || '';
            if (!url) {
              setState('error');
              return;
            }
            const fresh = new Audio(url);
            fresh.volume = 0.85;
            fresh.addEventListener('timeupdate', () => {
              const duration = fresh.duration || 30;
              setProgress(Math.min(100, (fresh.currentTime / duration) * 100));
            });
            fresh.addEventListener('ended', () => {
              setProgress(0);
              setState('paused');
            });
            audioRef.current = fresh;
            fresh
              .play()
              .then(() => setState('playing'))
              .catch(() => setState('blocked'));
          })
          .catch(() => setState('error'));
      }
      return;
    }
    if (audio.paused) {
      audio
        .play()
        .then(() => setState('playing'))
        .catch(() => setState('blocked'));
    } else {
      audio.pause();
      setState('paused');
    }
  };

  const ro = locale === 'ro';
  const label =
    state === 'playing'
      ? ro ? 'Pauză' : 'Pause'
      : state === 'loading'
        ? ro ? 'Se încarcă…' : 'Loading…'
        : state === 'blocked'
          ? ro ? 'Ascultă previzualizarea' : 'Play preview'
          : ro ? 'Ascultă' : 'Play';

  return (
    <div className={`profile-song ${state === 'playing' ? 'is-playing' : ''}`} role="region" aria-label={ro ? 'Melodia profilului' : 'Profile song'}>
      {music.artwork ? (
        <img className="profile-song-art" src={music.artwork} alt="" />
      ) : (
        <span className="profile-song-art profile-song-art-fallback" aria-hidden="true"><Icon name="music" size={22} /></span>
      )}
      <div className="profile-song-body">
        <span className="profile-song-kicker">
          <Icon name="music" size={11} /> {ro ? 'Melodia profilului · pornește automat' : 'Profile song · plays automatically'}
        </span>
        <div className="profile-song-line">
          <strong>{music.title}</strong>
          {music.artist && <span> — {music.artist}</span>}
        </div>
        <div className="profile-song-meta">
          <span className={`profile-song-source source-${music.source}`}>{music.source === 'spotify' ? 'Spotify' : 'Deezer'}</span>
          <span>{ro ? 'Previzualizare gratuită de 30 de secunde · fără abonament' : 'Free 30-second preview · no subscription'}</span>
          <a href={music.url} target="_blank" rel="noreferrer">
            {ro ? 'Deschide melodia întreagă' : 'Open the full song'}
          </a>
        </div>
        <div className="profile-song-progress" aria-hidden="true"><span style={{ width: `${progress}%` }} /></div>
        {state === 'blocked' && (
          <p className="profile-song-note">
            {ro
              ? 'Browserul a oprit pornirea automată. Apasă „Ascultă previzualizarea”.'
              : 'The browser blocked automatic playback. Press “Play preview”.'}
          </p>
        )}
        {state === 'error' && (
          <p className="profile-song-note profile-song-note-error">
            {ro ? 'Previzualizarea nu este disponibilă acum. Încearcă din nou peste câteva secunde.' : 'The preview is not available now. Try again in a few seconds.'}
          </p>
        )}
      </div>
      <button type="button" className="profile-song-btn" onClick={toggle} disabled={state === 'loading'}>
        <Icon name={state === 'playing' ? 'pause' : 'play'} size={15} />
        <span>{label}</span>
      </button>
    </div>
  );
}

// Editor for the signed-in member (Account page).
export function ProfileMusicEditor({
  current,
  onSave,
  tx,
  locale,
}: {
  current: ProfileMusic | null;
  onSave: (music: ProfileMusic | null) => Promise<boolean>;
  tx: (en: string, ro: string) => string;
  locale: Locale;
}) {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<ProfileMusic[]>([]);
  const [selected, setSelected] = useState<ProfileMusic | null>(current);
  const [busy, setBusy] = useState(false);
  const [saving, setSaving] = useState(false);
  const [playing, setPlaying] = useState<string>('');
  const [error, setError] = useState<string | null>(null);
  const [note, setNote] = useState<string | null>(null);
  const audioRef = usePreviewAudio();

  useEffect(() => {
    setSelected(current);
  }, [current?.deezerId, current?.url, current?.title]);

  const stopPreview = () => {
    if (audioRef.current) {
      try {
        audioRef.current.pause();
      } catch {
        // ignore
      }
    }
    setPlaying('');
  };

  const playTrack = (track: ProfileMusic) => {
    if (!track.previewUrl) return;
    const key = `${track.deezerId ?? track.url}`;
    if (playing === key && audioRef.current && !audioRef.current.paused) {
      stopPreview();
      return;
    }
    stopPreview();
    const audio = new Audio(track.previewUrl);
    audio.volume = 0.85;
    audio.addEventListener('ended', () => setPlaying(''));
    audioRef.current = audio;
    setPlaying(key);
    audio.play().catch(() => {
      setPlaying('');
      setError(tx('The browser blocked playback. Press play again.', 'Browserul a oprit redarea. Apasă din nou redare.'));
    });
  };

  const search = async (event: FormEvent) => {
    event.preventDefault();
    const text = query.trim();
    if (!text) return;
    setBusy(true);
    setError(null);
    setNote(null);
    stopPreview();
    try {
      const isLink = /^https?:\/\//i.test(text) || /^spotify:track:/i.test(text);
      const response = await gatewayMusic(isLink ? { url: text } : { q: text });
      setResults(response.tracks);
      if (response.track) {
        setSelected(response.track);
        playTrack(response.track);
      } else {
        setSelected(null);
        setError(response.error || tx('No song with a free 30-second preview was found.', 'Nu am găsit nicio piesă cu previzualizare gratuită de 30 de secunde.'));
      }
    } catch {
      setError(tx('Cannot reach the TRILORA music lookup. Check the internet connection.', 'Serviciul de muzică TRILORA nu răspunde. Verifică conexiunea la internet.'));
    }
    setBusy(false);
  };

  const save = async (music: ProfileMusic | null) => {
    setSaving(true);
    setError(null);
    setNote(null);
    const ok = await onSave(music);
    setSaving(false);
    if (!ok) {
      setError(tx('Could not save the profile song. Try again.', 'Melodia profilului nu a putut fi salvată. Încearcă din nou.'));
      return;
    }
    if (music) {
      setNote(tx('Song saved. It plays automatically when someone opens your profile.', 'Melodia este salvată. Pornește automat când cineva îți deschide profilul.'));
    } else {
      stopPreview();
      setSelected(null);
      setResults([]);
      setNote(tx('Profile song removed.', 'Melodia profilului a fost ștearsă.'));
    }
  };

  const ro = locale === 'ro';

  return (
    <section className="info-card account-music-card">
      <div className="info-card-head">
        <span className="info-card-icon"><Icon name="music" size={18} /></span>
        <div>
          <h2>{tx('Profile song (Spotify / Deezer)', 'Melodia profilului (Spotify / Deezer)')}</h2>
          <p>
            {tx(
              'Paste a Spotify or Deezer track link, or type a song name. TRILORA plays the free 30-second preview when someone opens your profile. No subscription is needed. Full songs open in Spotify or Deezer.',
              'Lipește un link Spotify sau Deezer ori scrie numele unei piese. TRILORA redă previzualizarea gratuită de 30 de secunde când cineva îți deschide profilul. Nu este nevoie de abonament. Melodia întreagă se deschide în Spotify sau Deezer.',
            )}
          </p>
        </div>
      </div>

      {current && (
        <div className="account-music-current">
          {current.artwork && <img src={current.artwork} alt="" />}
          <div>
            <span>{tx('Current profile song', 'Melodia actuală a profilului')}</span>
            <strong>{current.title}</strong>
            <small>{current.artist} · {current.source === 'spotify' ? 'Spotify' : 'Deezer'}</small>
          </div>
          <button type="button" className="btn btn-small btn-ghost" onClick={() => save(null)} disabled={saving}>
            <Icon name="trash" size={12} /> {tx('Remove', 'Șterge')}
          </button>
        </div>
      )}

      <form className="account-music-search" onSubmit={search}>
        <label htmlFor="profile-music-query">{tx('Spotify / Deezer link or song name', 'Link Spotify / Deezer sau nume piesă')}</label>
        <div className="account-music-search-row">
          <input
            id="profile-music-query"
            type="text"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder={tx('https://open.spotify.com/track/… or https://www.deezer.com/track/… or a song name', 'https://open.spotify.com/track/… sau https://www.deezer.com/track/… sau numele unei piese')}
            maxLength={300}
          />
          <button type="submit" className="btn btn-primary" disabled={busy || !query.trim()}>
            <Icon name="search" size={13} /> {busy ? tx('Searching…', 'Se caută…') : tx('Find song', 'Caută melodia')}
          </button>
        </div>
      </form>

      {results.length > 0 && (
        <div className="account-music-results">
          {results.map((track) => {
            const key = `${track.deezerId ?? track.url}`;
            const isSelected = selected ? `${selected.deezerId ?? selected.url}` === key : false;
            return (
              <div className={`account-music-result ${isSelected ? 'is-selected' : ''}`} key={key}>
                {track.artwork ? <img src={track.artwork} alt="" /> : <span className="account-music-art" aria-hidden="true"><Icon name="music" size={18} /></span>}
                <div className="account-music-info">
                  <strong>{track.title}</strong>
                  <span>{track.artist} · {track.source === 'spotify' ? 'Spotify' : 'Deezer'}</span>
                </div>
                <button type="button" className="btn btn-small btn-ghost" onClick={() => playTrack(track)}>
                  <Icon name={playing === key ? 'pause' : 'play'} size={12} /> {playing === key ? tx('Pause', 'Pauză') : tx('Preview 30s', 'Previzualizare 30s')}
                </button>
                <button type="button" className="btn btn-small btn-primary" onClick={() => save(track)} disabled={saving}>
                  <Icon name="check" size={12} /> {saving ? tx('Saving…', 'Se salvează…') : tx('Use this song', 'Folosește melodia')}
                </button>
              </div>
            );
          })}
        </div>
      )}

      {selected && results.length === 0 && (
        <div className="account-music-actions">
          <button type="button" className="btn btn-small btn-primary" onClick={() => save(selected)} disabled={saving}>
            <Icon name="check" size={12} /> {saving ? tx('Saving…', 'Se salvează…') : tx('Save this song', 'Salvează melodia')}
          </button>
        </div>
      )}

      {error && <p className="form-error account-music-message" role="alert">{error}</p>}
      {note && <p className="account-note account-note-ok account-music-message" role="status"><Icon name="check" size={13} /> {note}</p>}
      <p className="account-small account-music-legal">
        {ro
          ? 'Previzualizarea de 30 de secunde este oferită public de Deezer. TRILORA nu descarcă melodia întreagă și nu ocolește niciun abonament sau drept de autor. Melodia întreagă rămâne în Spotify sau Deezer.'
          : 'The 30-second preview is published publicly by Deezer. TRILORA does not download the full song and does not bypass any subscription or copyright. The full song stays in Spotify or Deezer.'}
      </p>
    </section>
  );
}
