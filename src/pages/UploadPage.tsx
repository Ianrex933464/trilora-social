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
    el.preload = 'auto';
    el.muted = true;
    (el as HTMLVideoElement).playsInline = true;
    let settled = false;
    let captureTimer = 0;
    const finish = (fn: () => void) => {
      if (settled) return;
      settled = true;
      window.clearTimeout(timer);
      window.clearTimeout(captureTimer);
      URL.revokeObjectURL(url);
      fn();
    };
    const fail = () => finish(() => reject(new Error('media')));
    const timer = window.setTimeout(fail, 15000);
    el.onerror = fail;
    el.onloadeddata = () => {
      const duration = Number.isFinite(el.duration) && el.duration > 0 ? Math.round(el.duration) : 0;
      if (kind === 'audio') {
        // No custom cover: the server uses the default MP3 thumbnail.
        finish(() => resolve({ duration, thumb: '' }));
        return;
      }
      const video = el as HTMLVideoElement;
      const width = video.videoWidth;
      const height = video.videoHeight;
      if (!width || !height) {
        // The browser read the container but cannot decode the video codec.
        fail();
        return;
      }
      const pick = duration > 1 ? Math.min(duration - 0.2, Math.max(0.2, duration * (0.15 + Math.random() * 0.65))) : 0;
      let captured = false;
      const capture = () => {
        if (captured || settled) return;
        captured = true;
        try {
          const scale = Math.min(1, 640 / width);
          const canvas = document.createElement('canvas');
          canvas.width = Math.max(1, Math.round(width * scale));
          canvas.height = Math.max(1, Math.round(height * scale));
          const ctx = canvas.getContext('2d');
          if (!ctx) {
            finish(() => resolve({ duration, thumb: '' }));
            return;
          }
          ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
          finish(() => resolve({ duration, thumb: canvas.toDataURL('image/jpeg', 0.86) }));
        } catch {
          finish(() => resolve({ duration, thumb: '' }));
        }
      };
      video.onseeked = () => {
        const withFrame = video as HTMLVideoElement & { requestVideoFrameCallback?: (callback: () => void) => number };
        if (typeof withFrame.requestVideoFrameCallback === 'function') withFrame.requestVideoFrameCallback(() => capture());
        else window.setTimeout(capture, 80);
      };
      captureTimer = window.setTimeout(capture, 5000);
      try {
        video.currentTime = pick;
      } catch {
        finish(() => resolve({ duration, thumb: '' }));
      }
    };
    el.src = url;
  });
}

const FFMPEG_CORE_BASE = 'https://cdn.jsdelivr.net/npm/@ffmpeg/core@0.12.6/dist/umd';

interface FfmpegProgress {
  progress: number;
  time: number;
}

interface FfmpegInstance {
  load: (options: { coreURL: string; wasmURL: string }) => Promise<void>;
  exec: (args: string[]) => Promise<number>;
  writeFile: (path: string, data: Uint8Array) => Promise<boolean>;
  readFile: (path: string) => Promise<Uint8Array | string>;
  on: (event: 'progress' | 'log', callback: (data: FfmpegProgress) => void) => void;
  terminate: () => void;
}

interface FfmpegGlobals {
  FFmpegWASM?: { FFmpeg: new () => FfmpegInstance };
  FFmpegUtil?: { toBlobURL: (url: string, mime: string) => Promise<string> };
}

function loadScriptOnce(src: string, globalName: keyof FfmpegGlobals): Promise<void> {
  const globals = window as unknown as FfmpegGlobals;
  if (globals[globalName]) return Promise.resolve();
  return new Promise((resolve, reject) => {
    const script = document.createElement('script');
    script.src = new URL(src, document.baseURI).href;
    script.async = true;
    script.onload = () => resolve();
    script.onerror = () => reject(new Error('ffmpeg-load'));
    document.head.appendChild(script);
  });
}

// Older MP4 files (MPEG-4 Part 2 "mp4v", Xvid, HEVC) use codecs that web
// browsers cannot play, so the player stays black. Convert those files to
// H.264 MP4 in the browser before upload. ffmpeg.wasm loads only when needed.
async function convertVideoToMp4(file: File, onProgress: (percent: number) => void): Promise<File> {
  await loadScriptOnce('vendor/ffmpeg/ffmpeg.js', 'FFmpegWASM');
  await loadScriptOnce('vendor/ffmpeg/util.js', 'FFmpegUtil');
  const globals = window as unknown as FfmpegGlobals;
  const FFmpeg = globals.FFmpegWASM?.FFmpeg;
  const toBlobURL = globals.FFmpegUtil?.toBlobURL;
  if (!FFmpeg || !toBlobURL) throw new Error('ffmpeg-load');
  const ffmpeg = new FFmpeg();
  ffmpeg.on('progress', (event) => {
    const value = Number(event?.progress);
    if (Number.isFinite(value)) onProgress(Math.max(0, Math.min(100, Math.round(value * 100))));
  });
  try {
    const coreURL = await toBlobURL(`${FFMPEG_CORE_BASE}/ffmpeg-core.js`, 'text/javascript');
    const wasmURL = await toBlobURL(`${FFMPEG_CORE_BASE}/ffmpeg-core.wasm`, 'application/wasm');
    await ffmpeg.load({ coreURL, wasmURL });
    const inputName = 'input';
    const outputName = 'output.mp4';
    await ffmpeg.writeFile(inputName, new Uint8Array(await file.arrayBuffer()));
    await ffmpeg.exec([
      '-i', inputName,
      '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '24', '-pix_fmt', 'yuv420p',
      '-c:a', 'aac', '-b:a', '128k',
      '-movflags', '+faststart',
      outputName,
    ]);
    const output = await ffmpeg.readFile(outputName);
    const bytes = typeof output === 'string' ? new TextEncoder().encode(output) : output;
    if (!bytes.length) throw new Error('ffmpeg-empty');
    const safeName = `${file.name.replace(/\.[^.]+$/, '') || 'video'}.mp4`;
    return new File([bytes as unknown as BlobPart], safeName, { type: 'video/mp4' });
  } finally {
    try {
      ffmpeg.terminate();
    } catch {
      // ignore cleanup errors
    }
  }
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
  const [workingLabel, setWorkingLabel] = useState('');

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
    setWorkingLabel(tx('Reading your file…', 'Se citește fișierul…'));
    resetFile();
    try {
      let currentFile = picked;
      let currentMime = mime;
      let info: { duration: number; thumb: string };
      if (type === 'video') {
        try {
          info = await loadMediaInfo(currentFile, 'video');
        } catch {
          setWorkingLabel(tx('Converting this video so browsers can play it…', 'Se convertește videoclipul pentru a putea fi redat…'));
          currentFile = await convertVideoToMp4(currentFile, (percent) => {
            setWorkingLabel(tx(`Converting this video so browsers can play it… ${percent}%`, `Se convertește videoclipul pentru a putea fi redat… ${percent}%`));
          });
          currentMime = 'video/mp4';
          info = await loadMediaInfo(currentFile, 'video');
        }
      } else if (type === 'music') {
        info = await loadMediaInfo(currentFile, 'audio');
      } else {
        info = { duration: 0, thumb: await loadImageFile(currentFile, 900, 900) };
      }
      const data = await readDataUrl(currentFile);
      setFile(currentFile);
      setFileBase64(data);
      setMimeType(currentMime);
      setPreviewName(currentFile.name);
      setDuration(info.duration);
      setAutoThumb(info.thumb);
      if (!title.trim()) setTitle(currentFile.name.replace(/\.[^.]+$/, '').slice(0, 80));
    } catch {
      setError(type === 'video'
        ? tx('The video could not be read or converted. Try another MP4 or WebM file.', 'Videoclipul nu a putut fi citit sau convertit. Încearcă alt fișier MP4 sau WebM.')
        : tx('The file could not be read. Try another file.', 'Fișierul nu a putut fi citit. Încearcă alt fișier.'));
      resetFile();
    }
    setWorkingLabel('');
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
              {working ? (workingLabel || tx('Reading your file…', 'Se citește fișierul…')) : tx('The real file is saved to TRILORA storage.', 'Fișierul real este salvat în stocarea TRILORA.')}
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
