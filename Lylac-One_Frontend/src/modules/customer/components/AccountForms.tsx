'use client';
// Account screens that talk to the backend (plan module 2.2): personal details, password change
// and account deletion. Addresses are in AddressBook (ADR 0041). Each one needs a signed-in customer.

import { useState, type FormEvent } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { Card } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { AlertDialog, AlertDialogAction, AlertDialogCancel, AlertDialogContent, AlertDialogDescription, AlertDialogFooter, AlertDialogHeader, AlertDialogTitle, AlertDialogTrigger } from '@/components/ui/alert-dialog';
import { authApi } from '@/services';
import { STORE_CODE, isApiError } from '@/lib/api';
import { useAuth } from '@/modules/auth/hooks/useAuth';
import { PASSWORD_RULE, passwordProblem, phoneProblem, splitName } from '@/modules/auth/validation';
import type { ReadableCustomer } from '@/types/api';
import { useT } from "@/i18n/LanguageProvider";

function Field({ label, id, ...input }: { label: string; id: string } & React.ComponentProps<typeof Input>) {
  return (
    <div>
      <Label htmlFor={id} className="text-xs font-semibold uppercase text-muted-foreground">{label}</Label>
      <Input id={id} className="mt-1.5 h-11" {...input} />
    </div>
  );
}

function SignInFirst() {
  const t = useT();
  return (
    <Card className="p-5 text-sm text-muted-foreground">{t("Sign in to see and change your account.")}</Card>
  );
}

function fullName(p?: ReadableCustomer) {
  const first = p?.billing?.firstName ?? p?.firstName ?? '';
  const last = p?.billing?.lastName ?? p?.lastName ?? '';
  return `${first} ${last}`.trim();
}

export function AccountSummary() {
  const t = useT();
  const { isAuthed, profile } = useAuth();
  if (!isAuthed) return <SignInFirst />;
  return (
    <Card className="p-5 space-y-3">
      <Field id="acc-user" label={t("Username")} value={profile?.userName ?? ''} readOnly />
      <Field id="acc-email" label={t("Email")} value={profile?.emailAddress ?? ''} readOnly />
    </Card>
  );
}

export function PersonalInfoForm() {
  const t = useT();
  const { isAuthed, profile, profileLoading } = useAuth();
  if (!isAuthed) return <SignInFirst />;
  if (profileLoading || !profile) return <Card className="p-5 text-sm text-muted-foreground">{t("Loading your details…")}</Card>;
  // Keyed so the form starts from the saved profile each time it loads.
  return <PersonalInfoFields key={profile.id ?? profile.userName ?? 'me'} profile={profile} />;
}

function PersonalInfoFields({ profile }: { profile: ReadableCustomer }) {
  const t = useT();
  const qc = useQueryClient();
  const [name, setName] = useState(fullName(profile));
  const [phone, setPhone] = useState(profile.billing?.phone ?? '');
  const [gender, setGender] = useState(profile.gender ?? '');
  const [saving, setSaving] = useState(false);

  const save = async (e: FormEvent) => {
    e.preventDefault();
    const { firstName, lastName } = splitName(name);
    if (!firstName) return toast.error(t("Enter your name."));
    const phoneError = phoneProblem(phone);
    if (phoneError) return toast.error(t(phoneError));
    setSaving(true);
    try {
      await authApi.updateProfile({
        emailAddress: profile.emailAddress ?? undefined,
        gender: gender || undefined,
        language: profile.language ?? undefined,
        // The home store stays as it is; the backend keeps it on update (ADR 0017).
        storeCode: profile.storeCode ?? STORE_CODE,
        billing: { ...(profile.billing ?? {}), firstName, lastName, phone: phone.trim() || null },
      });
      await qc.invalidateQueries({ queryKey: ['profile'] });
      toast.success(t("Your details are saved."));
    } catch (err) {
      toast.error(isApiError(err) ? err.message : t("Could not save your details."));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Card className="p-5">
      <form onSubmit={save} className="space-y-3">
        <Field id="pi-name" label={t("Full Name")} value={name} onChange={(e) => setName(e.target.value)} autoComplete="name" />
        <Field id="pi-email" label={t("Email")} value={profile.emailAddress ?? ''} readOnly />
        <Field id="pi-phone" label={t("Phone")} type="tel" value={phone} onChange={(e) => setPhone(e.target.value)} autoComplete="tel" />
        <div>
          <Label className="text-xs font-semibold uppercase text-muted-foreground">{t("Gender")}</Label>
          <Select value={gender} onValueChange={setGender}>
            <SelectTrigger className="mt-1.5 h-11"><SelectValue placeholder={t("Prefer not to say")} /></SelectTrigger>
            <SelectContent><SelectItem value="M">{t("Male")}</SelectItem><SelectItem value="F">{t("Female")}</SelectItem></SelectContent>
          </Select>
        </div>
        <Button type="submit" className="rounded-full" disabled={saving}>{saving ? t("Saving…") : t("Save Changes")}</Button>
      </form>
    </Card>
  );
}

export function ChangePasswordForm() {
  const t = useT();
  const { isAuthed, profile } = useAuth();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [repeat, setRepeat] = useState('');
  const [saving, setSaving] = useState(false);
  if (!isAuthed) return <SignInFirst />;

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (!current) return toast.error(t("Enter your current password."));
    const problem = passwordProblem(next);
    if (problem) return toast.error(t(problem));
    if (next !== repeat) return toast.error(t("The new passwords do not match."));
    if (!profile?.userName) return toast.error(t("Your profile has not loaded yet. Try again in a moment."));
    setSaving(true);
    try {
      await authApi.changePassword({ username: profile.userName, current, password: next, repeatPassword: repeat });
      setCurrent(''); setNext(''); setRepeat('');
      toast.success(t("Your password is changed."));
    } catch (err) {
      const status = isApiError(err) ? err.status : undefined;
      toast.error(status === 400 ? t("Your current password is not right.") : t("Could not change your password. Please try again."));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Card className="p-5">
      <form onSubmit={submit} className="space-y-3">
        <Field id="pw-current" label={t("Current Password")} type="password" value={current} onChange={(e) => setCurrent(e.target.value)} autoComplete="current-password" />
        <Field id="pw-new" label={t("New Password")} type="password" value={next} onChange={(e) => setNext(e.target.value)} autoComplete="new-password" />
        <Field id="pw-repeat" label={t("Confirm New Password")} type="password" value={repeat} onChange={(e) => setRepeat(e.target.value)} autoComplete="new-password" />
        <p className="text-xs text-muted-foreground">{t(PASSWORD_RULE)}</p>
        <Button type="submit" className="rounded-full" disabled={saving}>{saving ? t("Updating…") : t("Update Password")}</Button>
      </form>
    </Card>
  );
}

export function DeleteAccountCard() {
  const t = useT();
  const { isAuthed, logout } = useAuth();
  const [deleting, setDeleting] = useState(false);
  if (!isAuthed) return <SignInFirst />;

  const confirm = async () => {
    setDeleting(true);
    try {
      await authApi.deleteAccount();
      toast.success(t("Your account is deleted."));
      logout();
    } catch {
      toast.error(t("Could not delete your account. Please try again."));
      setDeleting(false);
    }
  };

  return (
    <Card className="p-5 border-destructive/30 bg-destructive/5">
      <h3 className="font-bold text-destructive">{t("Delete your Lylac One account")}</h3>
      <p className="text-sm text-muted-foreground mt-2">{t("Your account and saved details are removed straight away. This cannot be undone.")}</p>
      <AlertDialog>
        <AlertDialogTrigger asChild><Button variant="destructive" className="mt-4 rounded-full" disabled={deleting}>{t("Delete My Account")}</Button></AlertDialogTrigger>
        <AlertDialogContent>
          <AlertDialogHeader><AlertDialogTitle>{t("Are you sure?")}</AlertDialogTitle><AlertDialogDescription>{t("This permanently deletes your account. You will be signed out.")}</AlertDialogDescription></AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>{t("Cancel")}</AlertDialogCancel>
            <AlertDialogAction onClick={confirm}>{t("Confirm Delete")}</AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </Card>
  );
}
