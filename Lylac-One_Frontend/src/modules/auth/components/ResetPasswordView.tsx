"use client";
// Sets a new password from the emailed reset link (plan module 2.5).

import { useEffect, useState, type FormEvent } from "react";
import Link from "next/link";
import { Loader2, Lock } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { authApi } from "@/services";
import { isApiError } from "@/lib/api";
import { PASSWORD_RULE, passwordProblem } from "@/modules/auth/validation";
import { useT } from "@/i18n/LanguageProvider";

type LinkState = "checking" | "valid" | "invalid" | "unreachable" | "done";

// No answer, or a server fault, says nothing about the link itself.
const isTemporary = (error: unknown) => isApiError(error) && (error.isNetwork || (error.status ?? 0) >= 500);

export function ResetPasswordView({ store, token }: { store: string; token: string }) {
  const t = useT();
  const [state, setState] = useState<LinkState>("checking");
  const [password, setPassword] = useState("");
  const [repeat, setRepeat] = useState("");
  const [busy, setBusy] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let live = true;
    authApi
      .verifyResetToken(store, token)
      .then(() => live && setState("valid"))
      .catch((error) => live && setState(isTemporary(error) ? "unreachable" : "invalid"));
    return () => {
      live = false;
    };
  }, [store, token, attempt]);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const problem = passwordProblem(password);
    if (problem) return toast.error(t(problem));
    if (password !== repeat) return toast.error(t("The passwords do not match."));
    setBusy(true);
    try {
      await authApi.setNewPassword(store, token, password);
      setState("done");
    } catch (error) {
      if (isTemporary(error)) toast.error(t("Your password was not changed. Please try again in a moment."));
      else setState("invalid");
    } finally {
      setBusy(false);
    }
  };

  return (
    <main className="min-h-screen flex items-center justify-center px-4 py-10">
      <Card className="w-full max-w-md p-6 space-y-4">
        <h1 className="text-xl font-bold">{t("Set a new password")}</h1>
        {state === "checking" && (
          <p className="text-sm text-muted-foreground flex items-center gap-2">
            <Loader2 className="w-4 h-4 animate-spin" /> {" "}{t("Checking your link…")}
          </p>
        )}
        {state === "invalid" && (
          <p className="text-sm text-muted-foreground">
            {t("This link has expired or was already used. Ask for a new one from the sign-in screen.")}
          </p>
        )}
        {state === "unreachable" && (
          <div className="space-y-3" role="alert">
            <p className="text-sm text-muted-foreground">{t("We could not check your link just now.")}</p>
            <Button
              type="button"
              className="rounded-full"
              onClick={() => {
                setState("checking");
                setAttempt((n) => n + 1);
              }}
            >
              {t("Try again")}
            </Button>
          </div>
        )}
        {state === "done" && (
          <p className="text-sm text-muted-foreground">{t("Your password is changed. You can sign in with it now.")}</p>
        )}
        {state === "valid" && (
          <form onSubmit={submit} className="space-y-3">
            {[
              { id: "reset-new", label: t("New Password"), value: password, set: setPassword },
              { id: "reset-repeat", label: t("Confirm New Password"), value: repeat, set: setRepeat },
            ].map((f) => (
              <div key={f.id}>
                <Label htmlFor={f.id} className="text-xs font-semibold uppercase text-muted-foreground">{f.label}</Label>
                <div className="relative mt-1.5">
                  <Lock className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
                  <Input
                    id={f.id}
                    type="password"
                    autoComplete="new-password"
                    value={f.value}
                    onChange={(e) => f.set(e.target.value)}
                    className="pl-10 h-11"
                  />
                </div>
              </div>
            ))}
            <p className="text-xs text-muted-foreground">{t(PASSWORD_RULE)}</p>
            <Button type="submit" className="w-full rounded-full" disabled={busy}>
              {busy && <Loader2 className="w-4 h-4 mr-2 animate-spin" />}
              {t("Save New Password")}
            </Button>
          </form>
        )}
        <Link href="/?view=auth" className="text-sm text-primary font-semibold">
          {t("Go to sign in")}
        </Link>
      </Card>
    </main>
  );
}
