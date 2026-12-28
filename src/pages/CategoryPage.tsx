import { useMemo, useState } from 'react';
import { MediaCard, TrackRow } from '../components/Media';
import { CommunitySidebar } from '../components/Sidebar';
import { PixelPal } from '../components/ui';
import { Icon } from '../components/Icons';
import { useStore } from '../store';
import type { TKey } from '../i18n';

type CategoryKind = 'video' | 'music' | 'image';
type SortMode = 'recent' | 'views' | 'likes';

const GROUP_LABELS: Record<string, { en: string; ro: string }> = {
  popular: { en: 'Popular genres', ro: 'Genuri populare' },
  classic: { en: 'Classic genres', ro: 'Genuri clasice' },
  urban: { en: 'Urban genres', ro: 'Genuri urbane' },
  romanian: { en: 'Romanian and regional', ro: 'Românesc și regional' },
  additional: { en: 'More genres', ro: 'Mai multe genuri' },
  entertainment: { en: 'Entertainment', ro: 'Divertisment' },
  knowledge: { en: 'Knowledge', ro: 'Cunoaștere' },
  creative: { en: 'Creative', ro: 'Creativ' },
  lifestyle: { en: 'Lifestyle', ro: 'Lifestyle' },
  information: { en: 'Information', ro: 'Informație' },
  regional: { en: 'Romanian and regional', ro: 'Românesc și regional' },
  community: { en: 'Community', ro: 'Comunitate' },
  photography: { en: 'Photography', ro: 'Fotografie' },
  nature: { en: 'Nature', ro: 'Natură' },
  culture: { en: 'Culture and hobbies', ro: 'Cultură și pasiuni' },
  other: { en: 'Other', ro: 'Altele' },
};

const ICONS: Record<string, string> = {
  sparkles: '✨', guitar: '🎸', disc: '💿', mic: '🎤', wave: '🌊', party: '🎉', club: '🪩',
  drum: '🥁', cloud: '☁️', coffee: '☕', sunset: '🌅', piano: '🎹', saxophone: '🎷', heart: '💗',
  bass: '🎸', sun: '☀️', trumpet: '🎺', road: '🛣️', leaf: '🍃', flame: '🔥', flash: '⚡',
  earth: '🌍', moon: '🌙', factory: '🏭', flask: '🧪', film: '🎬', gamepad: '🎮', star: '⭐',
  lotus: '🪷', accordion: '🪗', smile: '😄', chip: '💻', wrench: '🔧', book: '📚', clapper: '🎞️',
  palette: '🎨', trophy: '🏆', plane: '✈️', paw: '🐾', car: '🚗', news: '📰', hanger: '👗',
  chef: '🍳', dumbbell: '🏋️', camera: '📷', flag: '🇷🇴', vhs: '📼', users: '👥', video: '🎬',
  mountain: '⛰️', building: '🏛️', bike: '🏍️', monitor: '🖥️', pen: '🖊️', image: '🖼️', clock: '🕰️',
};

const FALLBACK: Record<CategoryKind, string[]> = {
  video: ['music-videos', 'comedy', 'gaming', 'technology', 'education', 'romanian-content'],
  music: ['pop', 'rock', 'electronic', 'hip-hop', 'jazz', 'folk'],
  image: ['photography', 'nature', 'landscapes', 'animals', 'art', 'travel'],
};

export function CategoryPage({ kind }: { kind: CategoryKind }) {
  const { state, L, t, locale } = useStore();
  const [category, setCategory] = useState('all');
  const [subcategory, setSubcategory] = useState('');
  const [sort, setSort] = useState<SortMode>('recent');

  const titleKey = kind === 'video' ? 'category.videoTitle' : kind === 'music' ? 'category.musicTitle' : 'category.imagesTitle';
  const subKey = kind === 'video' ? 'category.videoSub' : kind === 'music' ? 'category.musicSub' : 'category.imagesSub';
  const palVariant = kind === 'video' ? 'green' : kind === 'music' ? 'pink' : 'blue';
  const tx = (en: string, ro: string) => (locale === 'en' ? en : ro);

  const catalog = useMemo(() => {
    if (kind === 'music') {
      const genres = state.genres ?? [];
      if (genres.length) {
        return genres.map((genre) => ({
          slug: genre.slug, name: genre.name, description: genre.description, icon: genre.icon,
          groupKey: genre.groupKey, subcategories: [] as { id: string; slug: string; name: { en: string; ro: string } }[],
        }));
      }
    } else {
      const cats = (state.categories ?? []).filter((cat) => cat.kind === kind);
      if (cats.length) {
        return cats.map((cat) => ({
          slug: cat.slug, name: cat.name, description: cat.description, icon: cat.icon,
          groupKey: cat.groupKey, subcategories: cat.subcategories,
        }));
      }
    }
    return FALLBACK[kind].map((slug) => ({
      slug,
      name: { en: t(`categories.${slug}` as TKey), ro: t(`categories.${slug}` as TKey) },
      description: { en: '', ro: '' }, icon: 'music', groupKey: 'popular', subcategories: [],
    }));
  }, [kind, state.genres, state.categories, t]);

  const baseItems = useMemo(() => state.media.filter((item) => item.type === kind), [state.media, kind]);
  const counts = useMemo(() => {
    const map: Record<string, number> = {};
    for (const item of baseItems) map[item.category] = (map[item.category] ?? 0) + 1;
    return map;
  }, [baseItems]);

  const selected = catalog.find((entry) => entry.slug === category) ?? null;
  const items = useMemo(() => {
    let filtered = category === 'all' ? baseItems : baseItems.filter((item) => item.category === category);
    if (subcategory) filtered = filtered.filter((item) => item.subcategory === subcategory);
    return [...filtered].sort((a, b) => {
      if (sort === 'views') return b.views - a.views;
      if (sort === 'likes') return b.likes.length - a.likes.length || b.views - a.views;
      return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
    });
  }, [baseItems, category, subcategory, sort]);

  const groups = useMemo(() => {
    const map = new Map<string, typeof catalog>();
    for (const entry of catalog) {
      const list = map.get(entry.groupKey) ?? [];
      list.push(entry);
      map.set(entry.groupKey, list);
    }
    return Array.from(map.entries());
  }, [catalog]);

  const sortLabel = t(`sort.${sort}` as TKey);
  const pickCategory = (slug: string) => { setCategory(slug); setSubcategory(''); };

  return (
    <div className="sheet category-sheet">
      <div className={`category-hero category-hero-${kind}`}>
        <div className="category-hero-text">
          <div className="breadcrumb">
            <a href="#/">{t('nav.home')}</a><span aria-hidden="true">/</span><span>{t(titleKey)}</span>
          </div>
          <h1>{t(titleKey)}</h1>
          <p>{t(subKey)}</p>
          {kind === 'music' && (
            <div className="hero-quick-links">
              <a href="#/radio" className="btn btn-pink btn-small"><Icon name="play" size={12} /> {tx('Radio stations', 'Stații radio')}</a>
              <a href="#/playlists" className="btn btn-ghost btn-small"><Icon name="list" size={12} /> {tx('Playlists', 'Playlist-uri')}</a>
            </div>
          )}
        </div>
        <div className="category-hero-pal" aria-hidden="true"><PixelPal variant={palVariant} /></div>
      </div>

      <div className="category-layout">
        <div className="main-col category-main">
          <div className="category-toolbar">
            <label className="sort-select">
              <span>{tx('Browse', 'Răsfoiește')}:</span>
              <select value={category} onChange={(event) => pickCategory(event.target.value)}>
                <option value="all">{tx(`All ${kind === 'image' ? 'images' : kind === 'music' ? 'music' : 'videos'}`, `Toate ${kind === 'image' ? 'imaginile' : kind === 'music' ? 'muzica' : 'video-urile'}`)}</option>
                {catalog.map((entry) => <option key={entry.slug} value={entry.slug}>{L(entry.name)} ({counts[entry.slug] ?? 0})</option>)}
              </select>
            </label>
            <label className="sort-select">
              <span>{t('sort.label')}:</span>
              <select value={sort} onChange={(event) => setSort(event.target.value as SortMode)}>
                <option value="recent">{t('sort.recent')}</option>
                <option value="views">{t('sort.views')}</option>
                <option value="likes">{t('sort.likes')}</option>
              </select>
            </label>
          </div>

          {selected && (
            <div className="category-current">
              <div>
                <h2>{L(selected.name)}</h2>
                {L(selected.description) && <p>{L(selected.description)}</p>}
              </div>
              <button type="button" className="btn btn-ghost btn-small" onClick={() => pickCategory('all')}>{tx('Show all', 'Arată tot')}</button>
            </div>
          )}

          {selected && selected.subcategories.length > 0 && (
            <div className="pill-tabs subcategory-tabs" role="group" aria-label={tx('Subcategories', 'Subcategorii')}>
              <button type="button" className={`pill-tab ${subcategory === '' ? 'active' : ''}`} onClick={() => setSubcategory('')}>{tx('All subcategories', 'Toate subcategoriile')}</button>
              {selected.subcategories.map((sub) => (
                <button type="button" key={sub.id} className={`pill-tab ${subcategory === sub.slug ? 'active' : ''}`} onClick={() => setSubcategory(sub.slug)}>{L(sub.name)}</button>
              ))}
            </div>
          )}

          {category === 'all' && (
            <section className="catalog-explorer" aria-label={tx('Browse categories', 'Răsfoiește categoriile')}>
              {groups.map(([groupKey, entries]) => (
                <div className="catalog-group" key={groupKey}>
                  <h2>{L(GROUP_LABELS[groupKey] ?? { en: groupKey, ro: groupKey })}</h2>
                  <div className="catalog-grid">
                    {entries.map((entry) => (
                      <button type="button" className={`catalog-card catalog-card-${kind}`} key={entry.slug} onClick={() => pickCategory(entry.slug)}>
                        <span className="catalog-icon" aria-hidden="true">{ICONS[entry.icon] ?? '🎵'}</span>
                        <span className="catalog-copy">
                          <strong>{L(entry.name)}</strong>
                          <small>{L(entry.description) || `${counts[entry.slug] ?? 0} ${tx('items', 'elemente')}`}</small>
                        </span>
                        <span className="catalog-count">{counts[entry.slug] ?? 0}</span>
                      </button>
                    ))}
                  </div>
                </div>
              ))}
            </section>
          )}

          <div className="section-head category-list-head">
            <h2>{selected ? L(selected.name) : tx('Latest uploads', 'Cele mai noi încărcări')}</h2>
            <span className="category-shown">{t('category.shown', { n: items.length, sort: sortLabel })}</span>
          </div>

          {items.length === 0 ? (
            <div className="empty-box">
              <Icon name="info" size={28} />
              <p>{tx('Nothing here yet. Upload the first item in this category.', 'Încă nu este nimic aici. Încarcă primul element în această categorie.')}</p>
              <a href="#/upload" className="btn btn-primary btn-small"><Icon name="upload" size={12} /> {t('nav.upload')}</a>
            </div>
          ) : kind === 'music' ? (
            <div className="track-list category-track-list">
              {items.map((item) => <TrackRow item={item} key={item.id} />)}
            </div>
          ) : (
            <div className="media-grid media-grid-4 category-grid">
              {items.map((item) => <MediaCard item={item} key={item.id} />)}
            </div>
          )}

          <div className="category-foot">
            <a href="#/" className="back-link"><Icon name="arrowLeft" size={12} /> {t('nav.home')}</a>
            <span className="category-foot-note">{L({ en: 'Classic layout · TRILORA content', ro: 'Aspect clasic · conținut TRILORA' })}</span>
          </div>
        </div>
        <CommunitySidebar />
      </div>
    </div>
  );
}
