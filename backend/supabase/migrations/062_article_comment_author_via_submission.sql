-- The article's app-user author is the reader whose submission became the
-- post: blogs.author_id is an editorial directory id (public.authors carries
-- no user link), while submitted_blogs.converted_blog_id points back at the
-- published row and submitted_blogs.user_id is the account. Editorial posts
-- with no such link simply have nobody to notify, which is correct.
begin;

create or replace function public.notify_article_comment_live()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  article_author uuid;
  article_title text;
begin
  if new.status <> 'Publish' then
    return new;
  end if;
  select sb.user_id, b.title into article_author, article_title
    from public.blogs b
    left join public.submitted_blogs sb on sb.converted_blog_id = b.id
   where b.id = new.blog_id;
  if tg_op = 'INSERT' or old.status <> 'Publish' then
    perform public.insert_live_notification(
      article_author, new.user_id, 'article_comment',
      'নতুন মন্তব্য: ' || left(coalesce(article_title, ''), 100),
      left(coalesce(new.content, ''), 160),
      new.blog_id::text || ':' || new.id::text,
      new.blog_id::text, new.id::text);
  elsif new.content is distinct from old.content then
    perform public.insert_live_notification(
      article_author, new.user_id, 'article_comment_edited',
      'মন্তব্য সম্পাদনা: ' || left(coalesce(article_title, ''), 100),
      left(coalesce(new.content, ''), 160),
      new.blog_id::text || ':' || new.id::text
        || ':e' || coalesce(extract(epoch from new.updated_at), extract(epoch from timezone('utc', now())))::bigint,
      new.blog_id::text, new.id::text);
  end if;
  return new;
end;
$$;

notify pgrst, 'reload schema';

commit;
