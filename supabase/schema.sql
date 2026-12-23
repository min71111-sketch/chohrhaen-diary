-- ============================================================
-- 초르핸일기장♥ Supabase 설정 SQL
-- Supabase 대시보드 → SQL Editor 에 전체 복사해서 붙여넣고 RUN 하세요.
-- 여러 번 실행해도 안전하도록 작성했습니다.
-- ============================================================

-- 1) 테이블 만들기 ------------------------------------------------
create table if not exists public.events (
  id text primary key,
  couple_code text not null,
  title text not null default '',
  event_date text not null,
  event_time text not null default '',
  color_tag text not null default '일상',
  memo text not null default '',
  author text not null default '초르',
  updated_at bigint not null default 0,
  deleted boolean not null default false
);
comment on table public.events is '초르핸일기장♥ 공유 캘린더 일정';

create table if not exists public.memos (
  id text primary key,
  couple_code text not null,
  title text not null default '',
  body text not null default '',
  items_json text not null default '[]',
  checklist_mode boolean not null default false,
  pinned boolean not null default false,
  author text not null default '초르',
  updated_at bigint not null default 0,
  deleted boolean not null default false
);
comment on table public.memos is '초르핸일기장♥ 공유 메모/체크리스트';

create table if not exists public.photos (
  id text primary key,
  couple_code text not null,
  photo_date text not null,
  caption text not null default '',
  author text not null default '초르',
  storage_path text not null default '',
  width integer not null default 0,
  height integer not null default 0,
  updated_at bigint not null default 0,
  deleted boolean not null default false
);
comment on table public.photos is '초르핸일기장♥ 공유 사진 기록(메타데이터)';

create index if not exists idx_events_couple on public.events (couple_code, event_date);
create index if not exists idx_memos_couple on public.memos (couple_code, updated_at desc);
create index if not exists idx_photos_couple on public.photos (couple_code, photo_date desc);

-- 2) Realtime DELETE/UPDATE 이벤트가 전체 컬럼(old)을 포함하도록 설정 ----
alter table public.events replica identity full;
alter table public.memos replica identity full;
alter table public.photos replica identity full;

-- 3) RLS + 접근 정책 (개인용 2인 앱: 테이블 접근 허용, couple_code로 앱에서 필터)
alter table public.events enable row level security;
alter table public.memos enable row level security;
alter table public.photos enable row level security;

drop policy if exists "events_anon_all" on public.events;
create policy "events_anon_all" on public.events
  for all to anon, authenticated
  using (true) with check (true);

drop policy if exists "memos_anon_all" on public.memos;
create policy "memos_anon_all" on public.memos
  for all to anon, authenticated
  using (true) with check (true);

drop policy if exists "photos_anon_all" on public.photos;
create policy "photos_anon_all" on public.photos
  for all to anon, authenticated
  using (true) with check (true);

grant usage on schema public to anon, authenticated;
grant select, insert, update, delete on public.events to anon, authenticated;
grant select, insert, update, delete on public.memos to anon, authenticated;
grant select, insert, update, delete on public.photos to anon, authenticated;

-- 4) Storage 버킷(diary-photos) + 정책 ------------------------------
insert into storage.buckets (id, name, public)
values ('diary-photos', 'diary-photos', true)
on conflict (id) do update set public = true;

drop policy if exists "diary_photos_anon_all" on storage.objects;
create policy "diary_photos_anon_all" on storage.objects
  for all to anon, authenticated
  using (bucket_id = 'diary-photos')
  with check (bucket_id = 'diary-photos');

-- 5) Realtime publication 에 세 테이블 등록 --------------------------
-- 이렇게 해 두면 events / memos / photos 가 바뀔 때마다
-- Supabase Realtime 이 두 휴대폰으로 WebSocket 알림을 보내줍니다.
do $$
begin
  if not exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    create publication supabase_realtime;
  end if;

  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'events'
  ) then
    execute 'alter publication supabase_realtime add table public.events';
  end if;

  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'memos'
  ) then
    execute 'alter publication supabase_realtime add table public.memos';
  end if;

  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'photos'
  ) then
    execute 'alter publication supabase_realtime add table public.photos';
  end if;
end $$;

-- 끝! 이제 Supabase → Project Settings → API 에서
-- Project URL 과 anon public key 를 복사해 앱의 [설정] 화면에 입력하세요.
