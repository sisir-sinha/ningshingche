(function (NC) {
  'use strict';

  function init() {
    const form = document.getElementById('login-form');
    if (!form) return;

    const message = document.getElementById('login-message');
    const error = document.getElementById('login-error');
    const password = document.getElementById('login-password');
    const toggle = document.querySelector('[data-password-toggle]');
    const button = form.querySelector('[data-login-submit]');

    function clearMessages() {
      message.textContent = '';
      message.classList.add('hidden');
      error.textContent = '';
      error.classList.add('hidden');
    }

    form.addEventListener('submit', async (event) => {
      event.preventDefault();
      clearMessages();
      const username = form.elements.username.value.trim();
      const secret = form.elements.password.value;
      if (!username || !secret) {
        error.textContent = 'Enter your username and password.';
        error.classList.remove('hidden');
        return;
      }

      NC.utils.setButtonLoading(button, true, 'Signing in…');
      try {
        // Keep the established server-side authentication and session handling.
        await NC.auth.login(username, secret, form.elements.remember.checked);
        form.reset();
        message.textContent = 'Signed in successfully.';
        message.classList.remove('hidden', 'notice-warning');
        message.classList.add('notice-success');
      } catch (cause) {
        error.textContent = cause?.message || 'Unable to sign in. Please try again.';
        error.classList.remove('hidden');
        form.elements.password.select();
      } finally {
        NC.utils.setButtonLoading(button, false);
      }
    });

    toggle?.addEventListener('click', () => {
      const visible = password.type === 'text';
      password.type = visible ? 'password' : 'text';
      toggle.innerHTML = `<i class="fa-regular ${visible ? 'fa-eye' : 'fa-eye-slash'}" aria-hidden="true"></i>`;
      toggle.setAttribute('aria-label', visible ? 'Show password' : 'Hide password');
      toggle.setAttribute('aria-pressed', String(!visible));
    });
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init, { once: true });
  else init();
})(window.NC);
