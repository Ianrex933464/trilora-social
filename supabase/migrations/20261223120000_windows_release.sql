-- Add Windows as an application platform and publish the Windows 1.0.0 release.
-- The primary download is trilora-setup.exe, which chooses the Rust build on
-- Windows 10/11 (64-bit) and the Go build on Windows 7/8/8.1.

do $$
declare c record;
begin
  for c in
    select conname from pg_constraint
    where conrelid = 'public.app_releases'::regclass
      and contype = 'c'
      and pg_get_constraintdef(oid) like '%platform%'
  loop
    execute format('alter table public.app_releases drop constraint %I', c.conname);
  end loop;
end $$;

alter table public.app_releases
  add constraint app_releases_platform_check check (platform in ('android','ios','windows'));

alter table public.app_releases
  add column if not exists extra_downloads jsonb not null default '[]'::jsonb;

insert into public.app_releases (
  platform, name, version, file_name, download_url, min_os, released_at,
  size_bytes, sha256, available, reason, source_url, notes, instructions, extra_downloads
) values (
  'windows',
  'TRILORA for Windows',
  '1.0.0',
  'trilora-setup.exe',
  'https://github.com/Ianrex933464/trilora-social/releases/download/v1.0.0/trilora-setup.exe',
  'Windows 7, 8, 8.1, 10 and 11',
  '2026-12-23',
  4745728,
  '0a42261933a843bf7e55b27c1e1081360cc75df111bb5ae1d0a3c246bde3cf4c',
  true,
  null,
  'https://github.com/Ianrex933464/trilora-social/tree/main/apps/windows',
  '[
    "Native Win32 app for the official TRILORA Supabase server. No Electron, WebView or browser runtime.",
    "Windows 10 and 11 (64-bit) use the Rust build, trilora-win10.exe. Windows 7, 8 and 8.1 use the Go 1.20 32-bit build, trilora-win7.exe.",
    "TRILORA Setup detects the Windows version and architecture, downloads the selected build when it is not next to setup, and checks its SHA-256.",
    "The server is fixed to the official TRILORA Supabase project. Only the public publishable key is embedded; the secret key is never included.",
    "The Windows executables were compiled on Linux and checked as Windows PE files. They were not run on a Windows machine during the build."
  ]'::jsonb,
  '[
    "Download trilora-setup.exe and open it.",
    "TRILORA Setup shows which build will be installed: Rust on Windows 10/11 (64-bit), Go on Windows 7/8/8.1.",
    "If the selected build is not next to setup, keep the internet connection on while setup downloads it from the official GitHub release.",
    "Setup installs TRILORA to %LOCALAPPDATA%\\TRILORA\\TRILORA.exe and creates Desktop and Start Menu shortcuts.",
    "You can also download the ZIP bundle with setup and both builds, or download a single build for your Windows version."
  ]'::jsonb,
  '[
    {"name":"trilora-win10.exe","label":"Windows 10/11 (64-bit) - Rust build","url":"https://github.com/Ianrex933464/trilora-social/releases/download/v1.0.0/trilora-win10.exe","sizeBytes":324096,"sha256":"65cc5712d73d294afdf5e1769d8520fdb9df9f5ea94cd3cf7343c3ed6bfb22b4","minOs":"Windows 10 and 11 (64-bit)","engine":"Rust"},
    {"name":"trilora-win7.exe","label":"Windows 7, 8, 8.1 - Go build","url":"https://github.com/Ianrex933464/trilora-social/releases/download/v1.0.0/trilora-win7.exe","sizeBytes":1684480,"sha256":"c0301433b9c3d350759d277c6930e505e455205be5a0eadf875fd25653b822fb","minOs":"Windows 7, 8 and 8.1","engine":"Go 1.20"},
    {"name":"trilora-windows-1.0.0.zip","label":"ZIP bundle - setup and both builds","url":"https://github.com/Ianrex933464/trilora-social/releases/download/v1.0.0/trilora-windows-1.0.0.zip","sizeBytes":2948788,"sha256":"12a41a58e9a370d5162de2ed00061a1751accdffcc1672d6ab610ceaa38d2fd5","minOs":"Windows 7-11","engine":"Bundle"}
  ]'::jsonb
)
on conflict (platform, version) do update set
  name = excluded.name,
  file_name = excluded.file_name,
  download_url = excluded.download_url,
  min_os = excluded.min_os,
  released_at = excluded.released_at,
  size_bytes = excluded.size_bytes,
  sha256 = excluded.sha256,
  available = excluded.available,
  reason = excluded.reason,
  source_url = excluded.source_url,
  notes = excluded.notes,
  instructions = excluded.instructions,
  extra_downloads = excluded.extra_downloads,
  updated_at = now();

-- Private upload folder for release binaries. Public read only; only admins upload.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'trilora-downloads', 'trilora-downloads', true, 52428800,
  array['application/octet-stream','application/zip','application/x-msdownload','application/vnd.microsoft.portable-executable']
)
on conflict (id) do update set
  public = true,
  file_size_limit = 52428800,
  allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "trilora downloads public read" on storage.objects;
create policy "trilora downloads public read" on storage.objects
  for select to anon, authenticated
  using (bucket_id = 'trilora-downloads');

drop policy if exists "trilora downloads admin insert" on storage.objects;
create policy "trilora downloads admin insert" on storage.objects
  for insert to authenticated
  with check (bucket_id = 'trilora-downloads' and public.is_admin());

drop policy if exists "trilora downloads admin update" on storage.objects;
create policy "trilora downloads admin update" on storage.objects
  for update to authenticated
  using (bucket_id = 'trilora-downloads' and public.is_admin())
  with check (bucket_id = 'trilora-downloads' and public.is_admin());

drop policy if exists "trilora downloads admin delete" on storage.objects;
create policy "trilora downloads admin delete" on storage.objects
  for delete to authenticated
  using (bucket_id = 'trilora-downloads' and public.is_admin());
