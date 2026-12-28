-- 068_registration_spam_guard.sql
-- Registration spam director, server side: a BEFORE INSERT trigger on
-- auth.users mirrors the app's EmailAuthRules so a throwaway mailbox or a
-- machine-shaped name/address is refused even when the request bypasses
-- the app entirely. Google sign-ups are skipped (the provider already
-- verified the address and supplies the name). The app validates first
-- and shows the Bengali wording; this trigger is the hard backstop.

create or replace function public.guard_registration_spam()
returns trigger
language plpgsql
set search_path = pg_catalog
as $$
declare
  mail text := lower(coalesce(new.email, ''));
  local_part text;
  domain text;
  base_local text;
  letters text;
  vowels int;
  full_name text := lower(coalesce(new.raw_user_meta_data ->> 'full_name', ''));
  disposable_domains text[] := array['10minutemail.com', '10minutemail.net', '20minutemail.com', 'guerrillamail.com', 'guerrillamail.net', 'guerrillamail.org', 'sharklasers.com', 'grr.la', 'spam4.me', 'mailinator.com', 'mailinator.net', 'mailinator2.com', 'notmailinator.com', 'tempmail.com', 'tempmail.net', 'tempmailo.com', 'temp-mail.org', 'temp-mail.io', 'tempmailaddress.com', 'throwawaymail.com', 'yopmail.com', 'yopmail.net', 'yopmail.fr', 'trashmail.com', 'trashmail.de', 'trashmail.net', 'getnada.com', 'nada.email', 'dispostable.com', 'fakeinbox.com', 'mailnesia.com', 'maildrop.cc', 'mintemail.com', 'mytrashmail.com', 'spambox.us', 'thankyou2010.com', 'wegwerfemail.de', 'einrot.com', 'mohmal.com', 'emailondeck.com', 'burnermail.io', 'mailcatch.com', 'spamgourmet.com', 'mailsac.com', 'harakirimail.com', 'jetable.org', 'incognitomail.org', 'throwaway.email', 'tempr.email', 'discard.email', 'cock.li', 'mail.tm', 'mail.gw', 'guerrillamailblock.com', 'guerillamail.com', '10minute-mail.com', 'tempail.com', 'gettempemail.com', 'mailexpire.com', 'mailforspam.com', 'spamhereplease.com', 'thisisnotmyrealemail.com', 'tempmail.plus', 'temp-mail.plus', 'meltmail.com', 'deadaddress.com', 'anonymmail.net', 'antichef.com', 'autoemail.us', 'tempinbox.com', 'trashmail.org', 'putthisinyourstudyguide.com'];
begin
  if coalesce(new.raw_app_meta_data -> 'providers', '[]'::jsonb) ? 'google' then
    return new;
  end if;
  if mail = '' or position('@' in mail) = 0 then
    return new;
  end if;

  local_part := split_part(mail, '@', 1);
  domain := split_part(mail, '@', 2);
  base_local := split_part(local_part, '+', 1);

  if exists (select 1 from unnest(disposable_domains) d
              where domain = d or domain like '%.' || d) then
    raise exception 'registration_rejected: temporary email'
      using errcode = '23514';
  end if;

  if local_part like '.%' or local_part like '%.' or local_part like '%..%'
     or domain like '%..%' then
    raise exception 'registration_rejected: email structure'
      using errcode = '23514';
  end if;

  if local_part ~ '\d{6,}' then
    raise exception 'registration_rejected: email digits'
      using errcode = '23514';
  end if;

  letters := regexp_replace(base_local, '[^a-z]', '', 'g');
  if letters = '' then
    raise exception 'registration_rejected: email letters'
      using errcode = '23514';
  end if;

  if position('qwerty' in local_part) > 0
     or position('asdfgh' in local_part) > 0
     or position('zxcvbn' in local_part) > 0
     or position('qazwsx' in local_part) > 0 then
    raise exception 'registration_rejected: email keyboard walk'
      using errcode = '23514';
  end if;

  if letters ~ '[bcdfghjklmnpqrstvwxz]{7}' then
    raise exception 'registration_rejected: email consonants'
      using errcode = '23514';
  end if;
  if length(letters) >= 10 and letters ~ '[bcdfghjklmnpqrstvwxz]{5}' then
    raise exception 'registration_rejected: email consonants'
      using errcode = '23514';
  end if;
  if letters ~ '(.)\1\1\1' then
    raise exception 'registration_rejected: email repeats'
      using errcode = '23514';
  end if;
  if length(letters) >= 12 then
    vowels := length(letters) - length(regexp_replace(letters, '[aeiouy]', '', 'g'));
    if vowels * 100 < length(letters) * 18 then
      raise exception 'registration_rejected: email vowels'
        using errcode = '23514';
    end if;
  end if;

  if full_name <> '' then
    if full_name ~ '[0-9@]' then
      raise exception 'registration_rejected: name characters'
        using errcode = '23514';
    end if;
    if full_name ~ '\.(com|net|org|io|bd|co|me|xyz|info|biz|site|online)\s*$' then
      raise exception 'registration_rejected: name suffix'
        using errcode = '23514';
    end if;
    if full_name ~ '[bcdfghjklmnpqrstvwxz]{5}' then
      raise exception 'registration_rejected: name shape'
        using errcode = '23514';
    end if;
    if full_name ~ '(.)\1\1\1' then
      raise exception 'registration_rejected: name repeats'
        using errcode = '23514';
    end if;
  end if;

  return new;
end;
$$;

drop trigger if exists guard_registration_spam on auth.users;
create trigger guard_registration_spam
  before insert on auth.users
  for each row execute function public.guard_registration_spam();
