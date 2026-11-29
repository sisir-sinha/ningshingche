-- Disposable fixture only: minimum book table required by 052.
create table public.pdf_books(
  id uuid primary key default gen_random_uuid(), title text not null,
  author_or_editor text, edition text, category text, book_published_date date,
  page_count integer, file_size_mb numeric, description text, link text, file_provider text
);
