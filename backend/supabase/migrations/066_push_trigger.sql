-- 066_push_trigger.sql
-- Every new user_notifications row also calls the push-notify edge
-- function (pg_net, fire-and-forget), which sends an FCM data message to
-- the recipient's devices. The shared secret lives in Vault; the same
-- value is the function's PUSH_WEBHOOK_SECRET secret. Until the Firebase
-- secrets are set the function answers 200 and sends nothing, so this
-- trigger is safe to ship first.

create extension if not exists pg_net;

create or replace function public.notify_push_on_notification()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  secret text;
begin
  select decrypted_secret into secret
    from vault.decrypted_secrets
   where name = 'push_webhook_secret'
   limit 1;

  perform net.http_post(
    url := 'https://slcpvmpsynkqdozvlsii.supabase.co/functions/v1/push-notify',
    headers := jsonb_build_object(
      'Content-Type', 'application/json',
      'X-Webhook-Secret', coalesce(secret, '')
    ),
    body := jsonb_build_object(
      'type', 'INSERT',
      'record', row_to_json(NEW)
    ),
    timeout_milliseconds := 10000
  );

  return new;
end;
$$;

drop trigger if exists user_notifications_push on public.user_notifications;
create trigger user_notifications_push
  after insert on public.user_notifications
  for each row execute function public.notify_push_on_notification();
