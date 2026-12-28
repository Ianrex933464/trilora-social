import { useMemo, useState, type ChangeEvent, type FormEvent } from 'react';
import { formatClock } from '../i18n';
import type { TKey } from '../i18n';
import { navigate } from '../router';
import { useStore } from '../store';
import type { MediaType } from '../types';
import { Icon } from '../components/Icons';
import { Avatar } from '../components/ui';

const TYPE_CATEGORIES: Record<MediaType, string[]> = {
  video: ['funny', 'animals', 'travel', 'city', 'music', 'food'],
  music: ['folk', 'rock', 'dance', 'pop'],
  image: ['autumn', 'city', 'nature', 'food', 'animals'],
};

const ACCEPT: Record<MediaType, string> = {
  video: 'video/mp4,video/webm',
  music: 'audio/mpeg,audio/mp4,audio/ogg,audio/wav',
  image: 'image/jpeg,image/png,image/webp,image/gif',
};

const MAX_BYTES = 20 * 1024 * 1024;

function mimeFor(file: File, fallback: string): string {
  if (file.type) return file.type;
  const ext = file.name.split('.').pop()?.toLowerCase() ?? '';
  if (ext === 'mp4') return 'video/mp4';
  if (ext === 'webm') return 'video/webm';
  if (ext === 'mp3') return 'audio/mpeg';
  if (ext === 'm4a') return 'audio/mp4';
  if (ext === 'ogg') return 'audio/ogg';
  if (ext === 'wav') return 'audio/wav';
  if (ext === 'png') return 'image/png';
  if (ext === 'webp') return 'image/webp';
  if (ext === 'gif') return 'image/gif';
  return fallback;
}

function readDataUrl(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error('read'));
    reader.onload = () => resolve(String(reader.result));
    reader.readAsDataURL(file);
  });
}

function loadImageFile(file: File, maxW: number, maxH: number): Promise<string> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error('image'));
    };
    img.onload = () => {
      const scale = Math.min(1, maxW / img.width, maxH / img.height);
      const w = Math.max(1, Math.round(img.width * scale));
      const h = Math.max(1, Math.round(img.height * scale));
      const canvas = document.createElement('canvas');
      canvas.width = w;
      canvas.height = h;
      const ctx = canvas.getContext('2d');
      URL.revokeObjectURL(url);
      if (!ctx) {
        reject(new Error('canvas'));
        return;
      }
      ctx.drawImage(img, 0, 0, w, h);
      resolve(canvas.toDataURL('image/jpeg', 0.86));
    };
    img.src = url;
  });
}

function loadMediaInfo(file: File, kind: 'video' | 'audio'): Promise<{ duration: number; thumb: string }> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const el = document.createElement(kind === 'video' ? 'video' : 'audio');
    el.preload = 'metadata';
    el.muted = true;
    (el as HTMLVideoElement).playsInline = true;
    const done = (result: { duration: number; thumb: string }) => {
      URL.revokeObjectURL(url);
      resolve(result);
    };
    const fail = () => {
      URL.revokeObjectURL(url);
      reject(new Error('media'));
    };
    el.onerror = fail;
    el.onloadedmetadata = () => {
      const duration = Number.isFinite(el.duration) && el.duration > 0 ? Math.round(el.duration) : 0;
      if (kind === 'audio') {
        // No custom cover: the server uses the default MP3 thumbnail.
        done({ duration, thumb: '' });
        return;
      }
      const video = el as HTMLVideoElement;
      const pick = duration > 1 ? Math.min(duration - 0.2, Math.max(0.2, duration * (0.15 + Math.random() * 0.65))) : 0;
      const capture = () => {
        try {
          const scale = Math.min(1, 640 / video.videoWidth);
          const canvas = document.createElement('canvas');
          canvas.width = Math.max(1, Math.round(video.videoWidth * scale));
          canvas.height = Math.max(1, Math.round(video.videoHeight * scale));
          const ctx = canvas.getContext('2d');
          if (!ctx) {
            done({ duration, thumb: '' });
            return;
          }
          ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
          done({ duration, thumb: canvas.toDataURL('image/jpeg', 0.86) });
        } catch {
          done({ duration, thumb: '' });
        }
      };
      video.onseeked = capture;
      try {
        video.currentTime = pick;
      } catch {
        done({ duration, thumb: '' });
      }
    };
    el.src = url;
  });
}

export function UploadPage() {
  const { state, currentUser, locale, t, L, uploadMedia, openAuth, showToast } = useStore();
  const tx = (en: string, ro: string) => (locale === 'en' ? en : ro);
  const [type, setType] = useState<MediaType>('video');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState('funny');
  const [subcategory, setSubcategory] = useState('');
  const [file, setFile] = useState<File | null>(null);
  const [fileBase64, setFileBase64] = useState<string | null>(null);
  const [mimeType, setMimeType] = useState('');
  const [autoThumb, setAutoThumb] = useState('');
  const [customThumb, setCustomThumb] = useState('');
  const [customThumbBase64, setCustomThumbBase64] = useState('');
  const [duration, setDuration] = useState(0);
  const [previewName, setPreviewName] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [working, setWorking] = useState(false);

  const categoryOptions = useMemo(() => {
    if (type === 'music') {
      const genres = state.genres ?? [];
      if (genres.length) return genres.map((genre) => ({ slug: genre.slug, label: L(genre.name) }));
    } else {
      const cats = (state.categories ?? []).filter((cat) => cat.kind === type);
      if (cats.length) return cats.map((cat) => ({ slug: cat.slug, label: L(cat.name) }));
    }
    return TYPE_CATEGORIES[type].map((key) => ({ slug: key, label: t(`categories.${key}` as TKey) }));
  }, [type, state.genres, state.categories, L, t]);
  const subcategoryOptions = useMemo(() => {
    if (type === 'music') return [];
    return (state.categories ?? []).find((cat) => cat.kind === type && cat.slug === category)?.subcategories ?? [];
  }, [type, category, state.categories]);
  const previewThumb = customThumb || autoThumb;

  if (!currentUser) {
    return (
      <div className="sheet">
        <div className="upload-gate">
          <span className="login-prompt-icon"><Icon name="lock" size={28} /></span>
          <h1>{t('upload.loginTitle')}</h1>
          <p>{t('upload.loginText')}</p>
          <div className="login-prompt-actions">
            <button type="button" className="btn btn-primary" onClick={() => openAuth('login')}>
              <Icon name="lock" size={13} /> {t('auth.login')}
            </button>
            <button type="button" className="btn btn-ghost" onClick={() => openAuth('register')}>
              <Icon name="plus" size={13} /> {t('auth.register')}
            </button>
          </div>
          <p className="upload-gate-hint">{t('auth.demoHint')}</p>
        </div>
      </div>
    );
  }

  const resetFile = () => {
    setFile(null);
    setFileBase64(null);
    setMimeType('');
    setAutoThumb('');
    setCustomThumb('');
    setCustomThumbBase64('');
    setDuration(0);
    setPreviewName('');
  };

  const changeType = (next: MediaType) => {
    setType(next);
    const nextCats = next === 'music'
      ? (state.genres ?? []).map((genre) => genre.slug)
      : (state.categories ?? []).filter((cat) => cat.kind === next).map((cat) => cat.slug);
    setCategory(nextCats[0] ?? TYPE_CATEGORIES[next][0]);
    setSubcategory('');
    setError(null);
    resetFile();
  };

  const pickFile = async (picked: File | undefined) => {
    if (!picked) return;
    setError(null);
    const allowed = ACCEPT[type].split(',');
    const mime = mimeFor(picked, allowed[0]);
    if (!allowed.includes(mime)) {
      setError(tx('This file type does not match the selected upload type.', 'Tipul fișierului nu corespunde tipului de încărcare ales.'));
      return;
    }
    if (picked.size > MAX_BYTES) {
      setError(tx('The file is larger than the 20 MB upload limit.', 'Fișierul depășește limita de 20 MB.'));
      return;
    }
    setWorking(true);
    resetFile();
    try {
      const data = await readDataUrl(picked);
      setFile(picked);
      setFileBase64(data);
      setMimeType(mime);
      setPreviewName(picked.name);
      if (type === 'video') {
        const info = await loadMediaInfo(picked, 'video');
        setDuration(info.duration);
        setAutoThumb(info.thumb);
      } else if (type === 'music') {
        const info = await loadMediaInfo(picked, 'audio');
        setDuration(info.duration);
        setAutoThumb(info.thumb);
      } else {
        setDuration(0);
        setAutoThumb(await loadImageFile(picked, 900, 900));
      }
      if (!title.trim()) setTitle(picked.name.replace(/\.[^.]+$/, '').slice(0, 80));
    } catch {
      setError(tx('The file could not be read. Try another file.', 'Fișierul nu a putut fi citit. Încearcă alt fișier.'));
      resetFile();
    }
    setWorking(false);
  };

  const pickCustomThumb = async (picked: File | undefined) => {
    if (!picked) return;
    if (!picked.type.startsWith('image/')) {
      setError(tx('The thumbnail must be an image file.', 'Miniatura trebuie să fie un fișier imagine.'));
      return;
    }
    setWorking(true);
    try {
      const data = await loadImageFile(picked, 900, 900);
      setCustomThumb(data);
      setCustomThumbBase64(data);
    } catch {
      setError(tx('The thumbnail could not be read.', 'Miniatura nu a putut fi citită.'));
    }
    setWorking(false);
  };

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (busy || working) return;
    setError(null);
    if (!title.trim()) {
      setError(t('upload.requiredTitle'));
      return;
    }
    if (!description.trim()) {
      setError(t('upload.requiredDesc'));
      return;
    }
    if (!fileBase64 || !file) {
      setError(tx('Choose a real file to upload.', 'Alege un fișier real pentru încărcare.'));
      return;
    }
    setBusy(true);
    const id = await uploadMedia({
      type,
      title,
      description,
      category,
      subcategory,
      thumb: type === 'image' ? '' : previewThumb || '',
      thumbBase64: type === 'image' ? undefined : customThumbBase64 || autoThumb || undefined,
      thumbMime: type === 'image' ? undefined : 'image/jpeg',
      duration: type === 'image' ? 0 : duration,
      fileBase64,
      mimeType,
      fileName: file.name,
    });
    setBusy(false);
    if (!id) {
      setError(tx('The upload failed. Check your connection and the file size, then try again.', 'Încărcarea nu a reușit. Verifică conexiunea și dimensiunea fișierului, apoi încearcă din nou.'));
      return;
    }
    showToast(t('upload.published'));
    navigate(`/media/${id}`);
  };

  return (
    <div className="sheet upload-sheet">
      <div className="upload-hero">
        <div>
          <div className="breadcrumb">
            <a href="#/">{t('nav.home')}</a>
            <span aria-hidden="true">/</span>
            <span>{t('nav.upload')}</span>
          </div>
          <h1>{t('upload.title')}</h1>
          <p>{t('upload.subtitle')}</p>
        </div>
        <span className="upload-hero-icon" aria-hidden="true">
          <Icon name="upload" size={34} />
        </span>
      </div>

      <div className="upload-layout">
        <form className="upload-form" onSubmit={submit} noValidate>
          <fieldset className="upload-type-field">
            <legend>{t('upload.type')}</legend>
            <div className="type-picker">
              {(
                [
                  { key: 'video', icon: 'film' },
                  { key: 'music', icon: 'music' },
                  { key: 'image', icon: 'camera' },
                ] as { key: MediaType; icon: 'film' | 'music' | 'camera' }[]
              ).map((option) => (
                <label key={option.key} className={`type-option ${type === option.key ? 'active' : ''}`}>
                  <input
                    type="radio"
                    name="upload-type"
                    value={option.key}
                    checked={type === option.key}
                    onChange={() => changeType(option.key)}
                  />
                  <Icon name={option.icon} size={20} />
                  <span>{t(option.key === 'video' ? 'upload.video' : option.key === 'music' ? 'upload.music' : 'upload.image')}</span>
                </label>
              ))}
            </div>
          </fieldset>

          <div className="form-field upload-file-field">
            <label htmlFor="upload-file">{tx('Choose your file', 'Alege fișierul')}</label>
            <input
              id="upload-file"
              className="upload-file-input"
              type="file"
              accept={ACCEPT[type]}
              onChange={(event: ChangeEvent<HTMLInputElement>) => { void pickFile(event.target.files?.[0]); event.target.value = ''; }}
            />
            <small>
              {type === 'video' && tx('MP4 or WebM, up to 20 MB. Duration is detected automatically.', 'MP4 sau WebM, până la 20 MB. Durata se detectează automat.')}
              {type === 'music' && tx('MP3, M4A, OGG or WAV, up to 20 MB.', 'MP3, M4A, OGG sau WAV, până la 20 MB.')}
              {type === 'image' && tx('JPG, PNG, WebP or GIF, up to 20 MB.', 'JPG, PNG, WebP sau GIF, până la 20 MB.')}
            </small>
            {file && (
              <p className="upload-file-picked">
                <Icon name="check" size={12} /> {previewName} · {(file.size / (1024 * 1024)).toFixed(2)} MB
                {type !== 'image' && duration > 0 && ` · ${formatClock(duration)}`}
              </p>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="upload-title">{t('upload.mediaTitle')}</label>
            <input
              id="upload-title"
              type="text"
              value={title}
              onChange={(event) => setTitle(event.target.value)}
              placeholder={t('upload.titlePlaceholder')}
              maxLength={80}
            />
          </div>

          <div className="form-field">
            <label htmlFor="upload-description">{t('upload.description')}</label>
            <textarea
              id="upload-description"
              value={description}
              onChange={(event) => setDescription(event.target.value)}
              placeholder={t('upload.descriptionPlaceholder')}
              rows={4}
              maxLength={600}
            />
          </div>

          <div className="form-row-2">
            <div className="form-field">
              <label htmlFor="upload-category">{t('upload.category')}</label>
              <select id="upload-category" value={category} onChange={(event) => { setCategory(event.target.value); setSubcategory(''); }}>
                {categoryOptions.map((option) => (
                  <option value={option.slug} key={option.slug}>
                    {option.label}
                  </option>
                ))}
              </select>
            </div>
            {subcategoryOptions.length > 0 && (
              <div className="form-field">
                <label htmlFor="upload-subcategory">{tx('Subcategory (optional)', 'Subcategorie (opțional)')}</label>
                <select id="upload-subcategory" value={subcategory} onChange={(event) => setSubcategory(event.target.value)}>
                  <option value="">{tx('None', 'Niciuna')}</option>
                  {subcategoryOptions.map((sub) => (
                    <option value={sub.slug} key={sub.id}>{L(sub.name)}</option>
                  ))}
                </select>
              </div>
            )}
            {type !== 'image' && (
              <div className="form-field upload-auto-thumb">
                <label htmlFor="upload-thumb-file">{tx('Thumbnail (optional)', 'Miniatură (opțional)')}</label>
                <input
                  id="upload-thumb-file"
                  className="upload-file-input"
                  type="file"
                  accept="image/*"
                  onChange={(event) => { void pickCustomThumb(event.target.files?.[0]); event.target.value = ''; }}
                />
                <small>
                  {type === 'video'
                    ? tx('Leave empty to use a random frame from the video.', 'Lasă gol pentru a folosi un cadru aleatoriu din video.')
                    : tx('Leave empty to use the default MP3 cover.', 'Lasă gol pentru a folosi coperta MP3 implicită.')}
                  {customThumb && ` ${tx('Your thumbnail is shown in the preview.', 'Miniatura ta apare în previzualizare.')}`}
                </small>
              </div>
            )}
          </div>

          {error && <p className="form-error" role="alert">{error}</p>}

          <div className="upload-submit-row">
            <button type="submit" className="btn btn-pink btn-big" disabled={busy || working || !file}>
              <Icon name="upload" size={15} /> {busy ? tx('Uploading…', 'Se încarcă…') : t('upload.publish')}
            </button>
            <span className="upload-submit-note">
              {working ? tx('Reading your file…', 'Se citește fișierul…') : tx('The real file is saved to TRILORA storage.', 'Fișierul real este salvat în stocarea TRILORA.')}
            </span>
          </div>
        </form>

        <aside className="sidebar upload-aside">
          <section className="side-box upload-preview-box">
            <div className="side-box-head side-head-green">
              <h2>{t('upload.preview')}</h2>
            </div>
            <div className="upload-preview-body">
              <div className="upload-preview-card">
                <div className="upload-preview-thumb">
                  {previewThumb ? (
                    <img src={previewThumb} alt="" />
                  ) : type === 'music' ? (
                    <img src="images/mp3-thumbnail.jpg" alt="" />
                  ) : (
                    <span className="upload-preview-empty"><Icon name={type === 'video' ? 'film' : 'camera'} size={22} /></span>
                  )}
                  {type === 'image' ? (
                    <span className="type-badge"><Icon name="camera" size={11} /></span>
                  ) : (
                    duration > 0 && <span className="duration-badge">{formatClock(duration)}</span>
                  )}
                </div>
                <strong>{title.trim() || t('upload.untitled')}</strong>
                <a href={`#/profile/${currentUser.username}`} className="upload-preview-author">
                  <Avatar user={currentUser} size={20} /> {currentUser.name}
                </a>
                <small>{t(`categories.${category}` as TKey)}</small>
              </div>
              <p className="upload-preview-desc">{description.trim() || t('upload.descriptionPlaceholder')}</p>
            </div>
          </section>

          <section className="side-box upload-tips">
            <div className="side-box-head side-head-pink">
              <h2>{t('upload.tipTitle')}</h2>
            </div>
            <ol>
              <li>{t('upload.tip1')}</li>
              <li>{t('upload.tip2')}</li>
              <li>{t('upload.tip3')}</li>
            </ol>
          </section>
        </aside>
      </div>
    </div>
  );
}
