# Kanz (خزنة)

Encrypted photo vault. Photos are encrypted on the phone, stored as ciphertext through a
Cloudflare Worker in Telegram, and the library comes back on a new phone after Google
sign-in plus the vault passphrase.

- `app/` the Android client (Kotlin, Compose)
- `worker/` the relay that holds the Telegram credential and verifies Google ID tokens

No key, token or personal address lives in this repository. Signing material and service
credentials come from GitHub secrets at build time.
