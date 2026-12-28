import { useState, type FormEvent } from 'react';
import { useStore } from '../store';
import type { Genre, RadioStation } from '../types';
import { Icon } from '../components/Icons';

const EMPTY_GENRE = { slug: '', nameEn: '', nameRo: '', descriptionEn: '', descriptionRo: '', groupKey: 'popular', icon: 'music', sortOrder: 0, active: true };
const EMPTY_STATION = { slug: '', nameEn: '', nameRo: '', genreSlug: '', descriptionEn: '', descriptionRo: '', artworkUrl: '', sortOrder: 0, active: true };

export function AdminLibraryPage() {
  const { state, isAdmin, locale, L, runAction, showToast } = useStore();
  const tx = (en: string, ro: string) => (locale === 'en' ? en : ro);
  const [genre, setGenre] = useState(EMPTY_GENRE);
  const [station, setStation] = useState(EMPTY_STATION);
  const [trackStationId, setTrackStationId] = useState('');
  const [track, setTrack] = useState({ title: '', artist: '', album: '', artworkUrl: '', audioUrl: '', duration: 0 });
  const [busy, setBusy] = useState(false);

  if (!isAdmin) {
    return (
      <div className="sheet"><div className="empty-box not-found-box">
        <span className="empty-icon"><Icon name="lock" size={34} /></span>
        <h1>{tx('Administrator access required', 'Acces de administrator necesar')}</h1>
        <p>{tx('Sign in with an administrator account to manage genres and radio stations.', 'Autentifică-te cu un cont de administrator pentru a gestiona genurile și stațiile radio.')}</p>
        <a href="#/account" className="btn btn-primary">{tx('Account', 'Cont')}</a>
      </div></div>
    );
  }

  const genres = [...(state.genres ?? [])].sort((a, b) => a.sortOrder - b.sortOrder);
  const stations = [...(state.radioStations ?? [])].sort((a, b) => a.sortOrder - b.sortOrder);
  const selectedStation = stations.find((entry) => entry.id === trackStationId) ?? stations[0] ?? null;

  const editGenre = (entry: Genre) => setGenre({
    slug: entry.slug, nameEn: entry.name.en, nameRo: entry.name.ro, descriptionEn: entry.description.en,
    descriptionRo: entry.description.ro, groupKey: entry.groupKey, icon: entry.icon, sortOrder: entry.sortOrder, active: entry.active,
  });
  const saveGenre = async (event: FormEvent) => {
    event.preventDefault(); setBusy(true);
    const ok = await runAction('/admin/genres', { method: 'POST', body: genre });
    setBusy(false);
    if (ok) { showToast(tx('Genre saved. All apps receive it from the shared backend.', 'Gen salvat. Toate aplicațiile îl primesc din backendul comun.')); setGenre(EMPTY_GENRE); }
  };
  const deleteGenre = async (entry: Genre) => {
    if (!window.confirm(tx(`Remove genre “${entry.name.en}”? Existing media keeps its category text, and stations using it stay without a genre.`, `Ștergi genul „${entry.name.ro}”? Media existentă își păstrează categoria, iar stațiile rămân fără gen.`))) return;
    await runAction(`/admin/genres/${encodeURIComponent(entry.slug)}`, { method: 'DELETE' });
  };

  const editStation = (entry: RadioStation) => setStation({
    slug: entry.slug, nameEn: entry.name.en, nameRo: entry.name.ro, genreSlug: entry.genreSlug ?? '',
    descriptionEn: entry.description.en, descriptionRo: entry.description.ro, artworkUrl: entry.artworkUrl, sortOrder: entry.sortOrder, active: entry.active,
  });
  const saveStation = async (event: FormEvent) => {
    event.preventDefault(); setBusy(true);
    const ok = await runAction('/admin/stations', { method: 'POST', body: station });
    setBusy(false);
    if (ok) { showToast(tx('Station saved.', 'Stație salvată.')); setStation(EMPTY_STATION); }
  };
  const deleteStation = async (entry: RadioStation) => {
    if (!window.confirm(tx(`Remove station “${entry.name.en}” and its curated track list? Uploaded music stays on TRILORA.`, `Ștergi stația „${entry.name.ro}” și lista ei de piste? Muzica încărcată rămâne pe TRILORA.`))) return;
    await runAction(`/admin/stations/${encodeURIComponent(entry.slug)}`, { method: 'DELETE' });
  };
  const addTrack = async (event: FormEvent) => {
    event.preventDefault();
    if (!selectedStation) return;
    setBusy(true);
    const ok = await runAction(`/admin/stations/${selectedStation.id}/tracks`, { method: 'POST', body: track });
    setBusy(false);
    if (ok) { showToast(tx('Licensed track added to station.', 'Pistă licențiată adăugată stației.')); setTrack({ title: '', artist: '', album: '', artworkUrl: '', audioUrl: '', duration: 0 }); }
  };
  const removeTrack = async (trackId: string, title: string) => {
    if (!window.confirm(tx(`Remove track “${title}” from this station?`, `Scoți piesa „${title}” din această stație?`))) return;
    await runAction(`/admin/radio-tracks/${trackId}`, { method: 'DELETE' });
  };

  return (
    <div className="sheet admin-library-sheet">
      <div className="playlists-hero">
        <div>
          <div className="breadcrumb"><a href="#/account">{tx('Account', 'Cont')}</a><span aria-hidden="true">/</span><span>{tx('Library admin', 'Administrare bibliotecă')}</span></div>
          <h1>{tx('Genres and radio stations', 'Genuri și stații radio')}</h1>
          <p>{tx('Changes are saved in Supabase and appear in every TRILORA client without rebuilding the apps.', 'Modificările se salvează în Supabase și apar în toate aplicațiile TRILORA fără a recompila aplicațiile.')}</p>
        </div>
        <span className="playlists-hero-icon" aria-hidden="true">🛠️</span>
      </div>

      <section className="admin-section">
        <h2>{tx('Music genres', 'Genuri muzicale')} <span className="count-badge">{genres.length}</span></h2>
        <form className="playlist-form" onSubmit={saveGenre}>
          <div className="form-row-2">
            <div className="form-field"><label htmlFor="g-slug">Slug</label><input id="g-slug" value={genre.slug} onChange={(event) => setGenre({ ...genre, slug: event.target.value.toLowerCase() })} required placeholder="synthwave" /></div>
            <div className="form-field"><label htmlFor="g-group">{tx('Group', 'Grup')}</label><select id="g-group" value={genre.groupKey} onChange={(event) => setGenre({ ...genre, groupKey: event.target.value })}><option value="popular">{tx('Popular', 'Populare')}</option><option value="classic">{tx('Classic', 'Clasice')}</option><option value="urban">{tx('Urban', 'Urbane')}</option><option value="romanian">{tx('Romanian and regional', 'Românesc și regional')}</option><option value="additional">{tx('Additional', 'Suplimentare')}</option></select></div>
          </div>
          <div className="form-row-2">
            <div className="form-field"><label htmlFor="g-en">{tx('English name', 'Nume engleză')}</label><input id="g-en" value={genre.nameEn} onChange={(event) => setGenre({ ...genre, nameEn: event.target.value })} required /></div>
            <div className="form-field"><label htmlFor="g-ro">{tx('Romanian name', 'Nume română')}</label><input id="g-ro" value={genre.nameRo} onChange={(event) => setGenre({ ...genre, nameRo: event.target.value })} required /></div>
          </div>
          <div className="form-row-2">
            <div className="form-field"><label htmlFor="g-den">{tx('English description', 'Descriere engleză')}</label><input id="g-den" value={genre.descriptionEn} onChange={(event) => setGenre({ ...genre, descriptionEn: event.target.value })} /></div>
            <div className="form-field"><label htmlFor="g-dro">{tx('Romanian description', 'Descriere română')}</label><input id="g-dro" value={genre.descriptionRo} onChange={(event) => setGenre({ ...genre, descriptionRo: event.target.value })} /></div>
          </div>
          <div className="form-row-3">
            <div className="form-field"><label htmlFor="g-icon">{tx('Icon key', 'Cheie pictogramă')}</label><input id="g-icon" value={genre.icon} onChange={(event) => setGenre({ ...genre, icon: event.target.value })} /></div>
            <div className="form-field"><label htmlFor="g-sort">{tx('Order', 'Ordine')}</label><input id="g-sort" type="number" value={genre.sortOrder} onChange={(event) => setGenre({ ...genre, sortOrder: Number(event.target.value) || 0 })} /></div>
            <label className="admin-check"><input type="checkbox" checked={genre.active} onChange={(event) => setGenre({ ...genre, active: event.target.checked })} /> {tx('Active', 'Activ')}</label>
          </div>
          <div className="playlist-form-actions">
            <button type="submit" className="btn btn-pink btn-small" disabled={busy}><Icon name="check" size={12} /> {tx('Save genre', 'Salvează genul')}</button>
            {genre.slug && <button type="button" className="btn btn-ghost btn-small" onClick={() => setGenre(EMPTY_GENRE)}>{tx('Clear', 'Golește')}</button>}
            <span className="form-hint">{tx('Use the same slug to edit an existing genre.', 'Folosește același slug pentru a edita un gen existent.')}</span>
          </div>
        </form>
        <div className="admin-table-wrap">
          <table className="admin-table">
            <thead><tr><th>{tx('Name', 'Nume')}</th><th>Slug</th><th>{tx('Group', 'Grup')}</th><th>{tx('Order', 'Ordine')}</th><th>{tx('Status', 'Stare')}</th><th /></tr></thead>
            <tbody>
              {genres.map((entry) => (
                <tr key={entry.id}><td><strong>{L(entry.name)}</strong><small>{L(entry.description)}</small></td><td><code>{entry.slug}</code></td><td>{entry.groupKey}</td><td>{entry.sortOrder}</td><td>{entry.active ? tx('Active', 'Activ') : tx('Hidden', 'Ascuns')}</td><td className="admin-row-actions"><button type="button" className="btn btn-ghost btn-small" onClick={() => editGenre(entry)}><Icon name="edit" size={11} /> {tx('Edit', 'Editează')}</button><button type="button" className="btn btn-ghost btn-small danger-link" onClick={() => { void deleteGenre(entry); }}><Icon name="trash" size={11} /> {tx('Remove', 'Scoate')}</button></td></tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      <section className="admin-section">
        <h2>{tx('Radio stations', 'Stații radio')} <span className="count-badge">{stations.length}</span></h2>
        <form className="playlist-form" onSubmit={saveStation}>
          <div className="form-row-3">
            <div className="form-field"><label htmlFor="s-slug">Slug</label><input id="s-slug" value={station.slug} onChange={(event) => setStation({ ...station, slug: event.target.value.toLowerCase() })} required placeholder="radio-jazz" /></div>
            <div className="form-field"><label htmlFor="s-genre">{tx('Genre', 'Gen')}</label><select id="s-genre" value={station.genreSlug} onChange={(event) => setStation({ ...station, genreSlug: event.target.value })}><option value="">{tx('No genre', 'Fără gen')}</option>{genres.map((entry) => <option key={entry.id} value={entry.slug}>{L(entry.name)}</option>)}</select></div>
            <div className="form-field"><label htmlFor="s-sort">{tx('Order', 'Ordine')}</label><input id="s-sort" type="number" value={station.sortOrder} onChange={(event) => setStation({ ...station, sortOrder: Number(event.target.value) || 0 })} /></div>
          </div>
          <div className="form-row-2">
            <div className="form-field"><label htmlFor="s-en">{tx('English name', 'Nume engleză')}</label><input id="s-en" value={station.nameEn} onChange={(event) => setStation({ ...station, nameEn: event.target.value })} required /></div>
            <div className="form-field"><label htmlFor="s-ro">{tx('Romanian name', 'Nume română')}</label><input id="s-ro" value={station.nameRo} onChange={(event) => setStation({ ...station, nameRo: event.target.value })} required /></div>
          </div>
          <div className="form-row-2">
            <div className="form-field"><label htmlFor="s-den">{tx('English description', 'Descriere engleză')}</label><input id="s-den" value={station.descriptionEn} onChange={(event) => setStation({ ...station, descriptionEn: event.target.value })} /></div>
            <div className="form-field"><label htmlFor="s-dro">{tx('Romanian description', 'Descriere română')}</label><input id="s-dro" value={station.descriptionRo} onChange={(event) => setStation({ ...station, descriptionRo: event.target.value })} /></div>
          </div>
          <div className="form-row-2">
            <div className="form-field"><label htmlFor="s-art">{tx('Artwork URL (optional)', 'URL imagine (opțional)')}</label><input id="s-art" value={station.artworkUrl} onChange={(event) => setStation({ ...station, artworkUrl: event.target.value })} placeholder="/images/station.jpg" /></div>
            <label className="admin-check"><input type="checkbox" checked={station.active} onChange={(event) => setStation({ ...station, active: event.target.checked })} /> {tx('Active', 'Activă')}</label>
          </div>
          <div className="playlist-form-actions">
            <button type="submit" className="btn btn-pink btn-small" disabled={busy}><Icon name="check" size={12} /> {tx('Save station', 'Salvează stația')}</button>
            {station.slug && <button type="button" className="btn btn-ghost btn-small" onClick={() => setStation(EMPTY_STATION)}>{tx('Clear', 'Golește')}</button>}
            <span className="form-hint">{tx('Use the same slug to edit a station.', 'Folosește același slug pentru a edita o stație.')}</span>
          </div>
        </form>
        <div className="admin-table-wrap">
          <table className="admin-table">
            <thead><tr><th>{tx('Station', 'Stație')}</th><th>Slug</th><th>{tx('Genre', 'Gen')}</th><th>{tx('Tracks', 'Piste')}</th><th>{tx('Status', 'Stare')}</th><th /></tr></thead>
            <tbody>
              {stations.map((entry) => (
                <tr key={entry.id}><td><strong>{L(entry.name)}</strong></td><td><code>{entry.slug}</code></td><td>{entry.genreSlug ?? '—'}</td><td>{entry.tracks.length}</td><td>{entry.active ? tx('Active', 'Activă') : tx('Hidden', 'Ascunsă')}</td><td className="admin-row-actions"><button type="button" className="btn btn-ghost btn-small" onClick={() => { editStation(entry); setTrackStationId(entry.id); }}><Icon name="edit" size={11} /> {tx('Edit', 'Editează')}</button><button type="button" className="btn btn-ghost btn-small danger-link" onClick={() => { void deleteStation(entry); }}><Icon name="trash" size={11} /> {tx('Remove', 'Scoate')}</button></td></tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {selectedStation && (
        <section className="admin-section">
          <h2>{tx('Tracks for', 'Piste pentru')} {L(selectedStation.name)} <span className="count-badge">{selectedStation.tracks.length}</span></h2>
          <p className="form-hint">{tx('Uploaded music with this station’s genre is added automatically. Add a track here only when you have permission or a licence for that audio URL.', 'Muzica încărcată cu genul acestei stații este adăugată automat. Adaugă o pistă aici doar dacă ai permisiunea sau licența pentru URL-ul audio.')}</p>
          <form className="playlist-form" onSubmit={addTrack}>
            <div className="form-row-3">
              <div className="form-field"><label htmlFor="t-title">{tx('Track title', 'Titlul piesei')}</label><input id="t-title" value={track.title} onChange={(event) => setTrack({ ...track, title: event.target.value })} required /></div>
              <div className="form-field"><label htmlFor="t-artist">{tx('Artist', 'Artist')}</label><input id="t-artist" value={track.artist} onChange={(event) => setTrack({ ...track, artist: event.target.value })} /></div>
              <div className="form-field"><label htmlFor="t-album">{tx('Album', 'Album')}</label><input id="t-album" value={track.album} onChange={(event) => setTrack({ ...track, album: event.target.value })} /></div>
            </div>
            <div className="form-row-3">
              <div className="form-field"><label htmlFor="t-audio">{tx('Authorized audio URL', 'URL audio autorizat')}</label><input id="t-audio" value={track.audioUrl} onChange={(event) => setTrack({ ...track, audioUrl: event.target.value })} required placeholder="https://…/track.mp3" /></div>
              <div className="form-field"><label htmlFor="t-art">{tx('Artwork URL', 'URL copertă')}</label><input id="t-art" value={track.artworkUrl} onChange={(event) => setTrack({ ...track, artworkUrl: event.target.value })} /></div>
              <div className="form-field"><label htmlFor="t-dur">{tx('Duration (seconds)', 'Durată (secunde)')}</label><input id="t-dur" type="number" min={0} value={track.duration} onChange={(event) => setTrack({ ...track, duration: Number(event.target.value) || 0 })} /></div>
            </div>
            <div className="playlist-form-actions">
              <button type="submit" className="btn btn-pink btn-small" disabled={busy}><Icon name="plus" size={12} /> {tx('Add licensed track', 'Adaugă pistă licențiată')}</button>
            </div>
          </form>
          <div className="playlist-items">
            {selectedStation.tracks.map((entry) => (
              <div className="playlist-item-row" key={entry.id}>
                <span className="playlist-item-num">{entry.source === 'media' ? 'AUTO' : 'CUR'}</span>
                <span className="playlist-item-main"><span><strong>{entry.title}</strong><small>{entry.artist} · {entry.source === 'media' ? tx('from uploaded TRILORA music', 'din muzica TRILORA încărcată') : tx('curated licensed track', 'pistă licențiată adăugată')}</small></span></span>
                {entry.source === 'curated' && <button type="button" className="ql-btn" onClick={() => { void removeTrack(entry.id, entry.title); }} title={tx('Remove track', 'Scoate pista')}><Icon name="trash" size={12} /></button>}
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
