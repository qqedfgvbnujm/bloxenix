# Bloxenix Supabase setup

The Android client uses the Supabase publishable key only. Never put the service-role key in the Android project, Gradle properties committed to Git, a website bundle, or a public repository.

## 1. Apply the database migration

From the repository root, install the Supabase CLI and run:

```bash
supabase login
supabase link --project-ref jnfggwdcicbayjttxuhd
supabase db push
```

The migration creates the Auth-linked `public.users` profile, the profile-creation trigger, RLS policies, and server-controlled field protection. It is designed for the currently empty users table. If the migration reports a schema/constraint error, stop and inspect the existing schema before manually changing anything.

## 2. Deploy account deletion

Deploy the Edge Function:

```bash
supabase functions deploy delete-account --project-ref jnfggwdcicbayjttxuhd
```

The function validates the caller's access token and deletes only the authenticated user's Auth record. The database foreign key removes that user's profile.

## 3. Verify function secrets

In Supabase Dashboard, open:

**Project Settings → Edge Functions → Secrets**

Confirm that `SUPABASE_SERVICE_ROLE_KEY` is available to Edge Functions. If it is not, add it there using the service-role/secret key from the project's API settings. Do not share or commit this value. `SUPABASE_URL` is provided by the Supabase Edge Functions runtime.

## 4. Auth settings

In **Authentication → Sign In / Providers**:

- Enable Email provider.
- Enable Anonymous Sign-Ins if guest mode should be available.
- Configure email confirmation and SMTP before testing production registration.

## 5. Test before release

1. Register with a new email and username.
2. Confirm the email if confirmation is enabled.
3. Sign in and verify that exactly one matching `public.users` profile is created.
4. Change the password and sign in again with the new password.
5. Test guest sign-in if enabled.
6. Delete a test account and verify its Auth record and profile are removed.
7. Check that a normal user cannot update role, currency, subscription, or progression fields through the REST API.

Do not test deletion with an account containing production data.
