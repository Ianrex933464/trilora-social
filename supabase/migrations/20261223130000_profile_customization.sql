-- More profile customization: cover/banner image and short tagline.
-- avatar_url already exists in public.profiles.

alter table public.profiles add column if not exists banner_url text;
alter table public.profiles add column if not exists tagline text not null default '';

create or replace function public.app_state() returns jsonb
language sql stable security invoker set search_path = public as $$
  select jsonb_build_object(
    'users', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', p.id, 'username', p.username, 'name', p.name, 'bio', p.bio, 'color', p.color,
        'location', p.location, 'joined', to_char(p.joined, 'YYYY-MM-DD'), 'verified', p.verified,
        'role', p.role, 'vip', p.vip, 'avatar_url', p.avatar_url, 'banner_url', p.banner_url, 'tagline', p.tagline,
        'following', coalesce((select jsonb_agg(f.following_id) from public.follows f where f.follower_id = p.id), '[]'::jsonb),
        'followers', coalesce((select jsonb_agg(f.follower_id) from public.follows f where f.following_id = p.id), '[]'::jsonb)
      ) order by p.created_at)
      from public.profiles p
    ), '[]'::jsonb),
    'media', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', m.id, 'type', m.type, 'title', m.title, 'description', m.description, 'userId', m.user_id,
        'category', m.category, 'thumb', m.thumb, 'fileUrl', m.file_url, 'mimeType', m.mime_type,
        'duration', m.duration, 'views', m.views, 'tags', to_jsonb(m.tags), 'featured', m.featured,
        'createdAt', m.created_at,
        'likes', coalesce((select jsonb_agg(l.user_id) from public.likes l where l.media_id = m.id), '[]'::jsonb)
      ) order by m.created_at desc)
      from public.media m
    ), '[]'::jsonb),
    'posts', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', p.id, 'userId', p.user_id, 'text', p.text, 'createdAt', p.created_at,
        'likes', coalesce((select jsonb_agg(l.user_id) from public.likes l where l.post_id = p.id), '[]'::jsonb)
      ) order by p.created_at desc)
      from public.posts p
    ), '[]'::jsonb),
    'comments', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', c.id, 'mediaId', c.media_id, 'userId', c.user_id, 'text', c.text, 'createdAt', c.created_at
      ) order by c.created_at asc)
      from public.comments c
    ), '[]'::jsonb),
    'messages', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', msg.id, 'from', msg.sender_id, 'to', msg.recipient_id, 'text', msg.text, 'read', msg.read, 'createdAt', msg.created_at
      ) order by msg.created_at asc)
      from public.messages msg
    ), '[]'::jsonb),
    'groups', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', c.id, 'name', c.name, 'description', c.description, 'thumb', c.thumb, 'category', c.category,
        'members', coalesce((select jsonb_agg(cm.user_id) from public.community_members cm where cm.community_id = c.id), '[]'::jsonb),
        'memberCount', (select count(*) from public.community_members cm where cm.community_id = c.id)
      ) order by c.created_at asc)
      from public.communities c
    ), '[]'::jsonb),
    'collections', '[]'::jsonb,
    'notifications', case when auth.uid() is null then '[]'::jsonb else coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', n.id, 'icon', n.icon, 'text', n.text, 'href', n.href, 'read', n.read, 'createdAt', n.created_at
      ) order by n.created_at desc)
      from public.notifications n
      where n.user_id = auth.uid()
    ), '[]'::jsonb) end,
    'currentUserId', auth.uid()::text,
    'version', 1
  );
$$;
revoke all on function public.app_state() from public;
grant execute on function public.app_state() to anon, authenticated;
