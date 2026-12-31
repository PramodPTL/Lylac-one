"use client";
import { useId, useState } from "react";
import { motion } from "framer-motion";
import {
  ArrowLeft,
  Mail,
  Lock,
  Phone,
  User as UserIcon,
  Eye,
  EyeOff,
  Heart,
  Loader2,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Card } from "@/components/ui/card";
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { toast } from "sonner";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { authApi } from "@/services";
import { STORE_CODE, isApiError } from "@/lib/api";
import { storeForNewSession } from "@/lib/storeContext";
import {
  PASSWORD_RULE,
  emailProblem,
  passwordProblem,
  phoneProblem,
  splitName,
} from "@/modules/auth/validation";
import type { FormEvent } from "react";
import type { LucideIcon } from "lucide-react";
import { useT } from "@/i18n/LanguageProvider";
import { msg } from "@/i18n/translate";

// Countries a shopper can register from. The backend needs a billing country code.
const COUNTRIES = [
  { code: "IN", name: msg("India") },
  { code: "NP", name: msg("Nepal") },
  { code: "BD", name: msg("Bangladesh") },
  { code: "LK", name: msg("Sri Lanka") },
  { code: "AE", name: msg("United Arab Emirates") },
  { code: "GB", name: msg("United Kingdom") },
  { code: "US", name: msg("United States") },
];

type AuthViewProps = {
  mode?: string;
  onBack: () => void;
  onSuccess?: () => void;
  onSwitchMode?: (mode: string) => void;
};

export function AuthView({
  mode = "login",
  onBack,
  onSuccess,
}: AuthViewProps) {
  const t = useT();
  // There is no phone verification step: the old OTP screen accepted any 4 digits (plan module 2.3).
  const [step, setStep] = useState(mode === "otp" ? "signup" : mode);
  const [showPass, setShowPass] = useState(false);
  const [form, setForm] = useState({
    name: "",
    email: "",
    phone: "",
    country: "IN",
    password: "",
  });
  const [busy, setBusy] = useState(false);
  const passwordId = useId();
  const countryId = useId();
  const { login, register } = useAuth();

  const submitLogin = async (e?: FormEvent) => {
    e?.preventDefault?.();
    if (!form.email || !form.password)
      return toast.error(t("Enter email & password"));
    setBusy(true);
    try {
      await login({ username: form.email, password: form.password });
      onSuccess?.();
    } catch {
      // AuthProvider shows the reason (wrong password, server unreachable).
    } finally {
      setBusy(false);
    }
  };
  const submitSignup = async (e?: FormEvent) => {
    e?.preventDefault?.();
    const { firstName, lastName } = splitName(form.name);
    const problem =
      (!firstName && t("Enter your name.")) ||
      emailProblem(form.email) ||
      phoneProblem(form.phone, true) ||
      passwordProblem(form.password);
    if (problem) return toast.error(t(problem));
    setBusy(true);
    try {
      const email = form.email.trim();
      await register({
        userName: email,
        emailAddress: email,
        firstName,
        lastName,
        password: form.password,
        repeatPassword: form.password,
        storeCode: storeForNewSession(STORE_CODE),
        language: "en",
        billing: {
          firstName,
          lastName,
          phone: form.phone.trim(),
          country: form.country,
        },
      });
      onSuccess?.();
    } catch (err) {
      if (isApiError(err) && err.status === 409) {
        toast.error(t("This email is already registered. Sign in instead."));
        setStep("login");
      } else if (isApiError(err) && err.isNetwork) {
        toast.error(t("Can't reach the server. Check your connection and try again."));
      } else {
        toast.error(isApiError(err) ? err.message : t("Registration failed. Please try again."));
      }
    } finally {
      setBusy(false);
    }
  };
  const submitForgot = async () => {
    const problem = emailProblem(form.email);
    if (problem) return toast.error(t(problem));
    setBusy(true);
    try {
      await authApi.requestPasswordReset(form.email);
      toast.success(t("If an account uses that email, a reset link is on its way."));
      setStep("login");
    } catch (err) {
      toast.error(
        isApiError(err) && err.isNetwork
          ? t("Can't reach the server. Check your connection and try again.")
          : t("We couldn't send the reset email just now. Please try again later."),
      );
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="min-h-screen bg-linear-to-br from-teal-50 via-white to-emerald-50 dark:from-background dark:via-background dark:to-background flex flex-col">
      <div className="p-4">
        <button aria-label={t("Back")}
          onClick={onBack}
          className="p-2 -ml-2 rounded-full hover:bg-muted"
        >
          <ArrowLeft className="w-5 h-5" />
        </button>
      </div>
      <div className="flex-1 flex items-center justify-center px-4 py-6">
        <motion.div
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          className="w-full max-w-md"
        >
          <div className="text-center mb-6">
            <div className="inline-flex items-center gap-2 mb-3">
              <div className="w-11 h-11 rounded-2xl bg-linear-to-br from-primary to-secondary flex items-center justify-center shadow-glow">
                <Heart className="w-6 h-6 text-white" fill="white" />
              </div>
              <span className="text-2xl font-bold text-primary">
                Lylac-<span className="text-secondary">One</span>
              </span>
            </div>
            <h1 className="text-2xl font-bold">
              {step === "login" && t("Welcome back")}
              {step === "signup" && t("Create your account")}
              {step === "forgot" && t("Reset password")}
            </h1>
            <p className="text-sm text-muted-foreground mt-1">
              {step === "login" && t("Sign in to continue ordering medicines")}
              {step === "signup" &&
                t("Order from your neighbourhood pharmacy")}
              {step === "forgot" &&
                t("Enter your email and we'll send a reset link")}
            </p>
          </div>

          <Card className="p-6 shadow-card">
            {step === "login" && (
              <form onSubmit={submitLogin} className="space-y-4">
                <Field
                  icon={Mail}
                  label={t("Email")}
                  type="email"
                  autoComplete="email"
                  value={form.email}
                  onChange={(v: string) => setForm({ ...form, email: v })}
                  placeholder="you@email.com"
                />
                <div>
                  <Label htmlFor={passwordId} className="text-xs font-semibold text-muted-foreground uppercase">
                    {t("Password")}
                  </Label>
                  <div className="relative mt-1.5">
                    <Lock className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
                    <Input
                      id={passwordId}
                      autoComplete="current-password"
                      type={showPass ? "text" : "password"}
                      value={form.password}
                      onChange={(e) =>
                        setForm({ ...form, password: e.target.value })
                      }
                      className="pl-10 pr-10 h-11"
                      placeholder={t("Enter password")}
                    />
                    <button aria-label={showPass ? t("Hide password") : t("Show password")}
                      type="button"
                      onClick={() => setShowPass(!showPass)}
                      className="absolute right-3 top-1/2 -translate-y-1/2 text-muted-foreground"
                    >
                      {showPass ? (
                        <EyeOff className="w-4 h-4" />
                      ) : (
                        <Eye className="w-4 h-4" />
                      )}
                    </button>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => setStep("forgot")}
                  className="text-xs text-primary font-semibold hover:underline"
                >
                  {t("Forgot password?")}
                </button>
                <Button
                  type="submit"
                  size="lg"
                  disabled={busy}
                  className="w-full rounded-full bg-secondary hover:bg-secondary/90 font-semibold"
                >
                  {busy && <Loader2 className="w-4 h-4 mr-2 animate-spin" />}
                  {t("Sign In")}
                </Button>
              </form>
            )}

            {step === "signup" && (
              <form onSubmit={submitSignup} className="space-y-4">
                <Field
                  icon={UserIcon}
                  label={t("Full Name")}
                  autoComplete="name"
                  value={form.name}
                  onChange={(v: string) => setForm({ ...form, name: v })}
                  placeholder={"Arjun Sharma"}
                />
                <Field
                  icon={Phone}
                  label={t("Phone")}
                  type="tel"
                  autoComplete="tel"
                  value={form.phone}
                  onChange={(v: string) => setForm({ ...form, phone: v })}
                  placeholder="+91 98765 43210"
                />
                <div>
                  <Label htmlFor={countryId} className="text-xs font-semibold text-muted-foreground uppercase">
                    {t("Country")}
                  </Label>
                  <Select
                    value={form.country}
                    onValueChange={(v) => setForm({ ...form, country: v })}
                  >
                    <SelectTrigger id={countryId} className="mt-1.5 h-11">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {COUNTRIES.map((c) => (
                        <SelectItem key={c.code} value={c.code}>
                          {t(c.name)}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>
                <Field
                  icon={Mail}
                  label={t("Email")}
                  type="email"
                  autoComplete="email"
                  value={form.email}
                  onChange={(v: string) => setForm({ ...form, email: v })}
                  placeholder="you@email.com"
                />
                <Field
                  icon={Lock}
                  label={t("Password")}
                  type="password"
                  autoComplete="new-password"
                  value={form.password}
                  onChange={(v: string) => setForm({ ...form, password: v })}
                  placeholder={t("Create a password")}
                />
                <p className="text-xs text-muted-foreground">{t(PASSWORD_RULE)}</p>
                <Button
                  type="submit"
                  size="lg"
                  disabled={busy}
                  className="w-full rounded-full bg-secondary hover:bg-secondary/90 font-semibold"
                >
                  {busy && <Loader2 className="w-4 h-4 mr-2 animate-spin" />}
                  {t("Create Account")}
                </Button>
              </form>
            )}

            {step === "forgot" && (
              <div className="space-y-4">
                <Field
                  icon={Mail}
                  label={t("Email")}
                  type="email"
                  autoComplete="email"
                  value={form.email}
                  onChange={(v: string) => setForm({ ...form, email: v })}
                  placeholder="you@email.com"
                />
                <Button
                  onClick={submitForgot}
                  size="lg"
                  disabled={busy}
                  className="w-full rounded-full bg-secondary hover:bg-secondary/90 font-semibold"
                >
                  {busy && <Loader2 className="w-4 h-4 mr-2 animate-spin" />}
                  {t("Send Reset Link")}
                </Button>
              </div>
            )}

          </Card>

          <div className="text-center mt-5 text-sm">
            {step === "login" && (
              <>
                {t("New to Lylac?")}{" "}
                <button
                  onClick={() => setStep("signup")}
                  className="text-primary font-bold"
                >
                  {t("Create account")}
                </button>
              </>
            )}
            {step === "signup" && (
              <>
                {t("Have an account?")}{" "}
                <button
                  onClick={() => setStep("login")}
                  className="text-primary font-bold"
                >
                  {t("Sign in")}
                </button>
              </>
            )}
            {step === "forgot" && (
              <button
                onClick={() => setStep("login")}
                className="text-primary font-bold"
              >
                {t("Back to login")}
              </button>
            )}
          </div>
        </motion.div>
      </div>
    </div>
  );
}

function Field({
  icon: Icon,
  label,
  value,
  onChange,
  placeholder,
  type = "text",
  autoComplete,
}: {
  icon: LucideIcon;
  label: string;
  value: string;
  onChange: (value: string) => void;
  placeholder?: string;
  type?: string;
  autoComplete: string;
}) {
  const id = useId();
  return (
    <div>
      <Label htmlFor={id} className="text-xs font-semibold text-muted-foreground uppercase">
        {label}
      </Label>
      <div className="relative mt-1.5">
        <Icon className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
        <Input
          id={id}
          autoComplete={autoComplete}
          type={type}
          value={value}
          onChange={(e) => onChange(e.target.value)}
          className="pl-10 h-11"
          placeholder={placeholder}
        />
      </div>
    </div>
  );
}
