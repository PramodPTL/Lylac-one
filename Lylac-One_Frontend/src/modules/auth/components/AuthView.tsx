"use client";
import { useState } from "react";
import { motion } from "framer-motion";
import {
  ArrowLeft,
  Mail,
  Lock,
  Phone,
  User as UserIcon,
  ShieldCheck,
  Sparkles,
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

// Countries a shopper can register from. The backend needs a billing country code.
const COUNTRIES = [
  { code: "IN", name: "India" },
  { code: "NP", name: "Nepal" },
  { code: "BD", name: "Bangladesh" },
  { code: "LK", name: "Sri Lanka" },
  { code: "AE", name: "United Arab Emirates" },
  { code: "GB", name: "United Kingdom" },
  { code: "US", name: "United States" },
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
  onSwitchMode,
}: AuthViewProps) {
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
  const { login, register } = useAuth();

  const submitLogin = async (e?: FormEvent) => {
    e?.preventDefault?.();
    if (!form.email || !form.password)
      return toast.error("Enter email & password");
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
      (!firstName && "Enter your name.") ||
      emailProblem(form.email) ||
      phoneProblem(form.phone, true) ||
      passwordProblem(form.password);
    if (problem) return toast.error(problem);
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
        toast.error("This email is already registered. Sign in instead.");
        setStep("login");
      } else if (isApiError(err) && err.isNetwork) {
        toast.error("Can't reach the server. Check your connection and try again.");
      } else {
        toast.error(isApiError(err) ? err.message : "Registration failed. Please try again.");
      }
    } finally {
      setBusy(false);
    }
  };
  const submitForgot = async () => {
    const problem = emailProblem(form.email);
    if (problem) return toast.error(problem);
    setBusy(true);
    try {
      await authApi.requestPasswordReset(form.email);
      toast.success("If an account uses that email, a reset link is on its way.");
      setStep("login");
    } catch (err) {
      toast.error(
        isApiError(err) && err.isNetwork
          ? "Can't reach the server. Check your connection and try again."
          : "We couldn't send the reset email just now. Please try again later.",
      );
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="min-h-screen bg-linear-to-br from-teal-50 via-white to-emerald-50 dark:from-background dark:via-background dark:to-background flex flex-col">
      <div className="p-4">
        <button aria-label="Back"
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
                Lylac<span className="text-secondary">One</span>
              </span>
            </div>
            <h1 className="text-2xl font-bold">
              {step === "login" && "Welcome back"}
              {step === "signup" && "Create your account"}
              {step === "forgot" && "Reset password"}
            </h1>
            <p className="text-sm text-muted-foreground mt-1">
              {step === "login" && "Sign in to continue ordering medicines"}
              {step === "signup" &&
                "Get 15-min delivery from nearby pharmacies"}
              {step === "forgot" &&
                "Enter your email and we'll send a reset link"}
            </p>
          </div>

          <Card className="p-6 shadow-card">
            {step === "login" && (
              <form onSubmit={submitLogin} className="space-y-4">
                <Field
                  icon={Mail}
                  label="Email"
                  type="email"
                  value={form.email}
                  onChange={(v: string) => setForm({ ...form, email: v })}
                  placeholder="you@email.com"
                />
                <div>
                  <Label className="text-xs font-semibold text-muted-foreground uppercase">
                    Password
                  </Label>
                  <div className="relative mt-1.5">
                    <Lock className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
                    <Input
                      type={showPass ? "text" : "password"}
                      value={form.password}
                      onChange={(e) =>
                        setForm({ ...form, password: e.target.value })
                      }
                      className="pl-10 pr-10 h-11"
                      placeholder="Enter password"
                    />
                    <button aria-label={showPass ? "Hide password" : "Show password"}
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
                  Forgot password?
                </button>
                <Button
                  type="submit"
                  size="lg"
                  disabled={busy}
                  className="w-full rounded-full bg-secondary hover:bg-secondary/90 font-semibold"
                >
                  {busy && <Loader2 className="w-4 h-4 mr-2 animate-spin" />}
                  Sign In
                </Button>
              </form>
            )}

            {step === "signup" && (
              <form onSubmit={submitSignup} className="space-y-4">
                <Field
                  icon={UserIcon}
                  label="Full Name"
                  value={form.name}
                  onChange={(v: string) => setForm({ ...form, name: v })}
                  placeholder="Arjun Sharma"
                />
                <Field
                  icon={Phone}
                  label="Phone"
                  type="tel"
                  value={form.phone}
                  onChange={(v: string) => setForm({ ...form, phone: v })}
                  placeholder="+91 98765 43210"
                />
                <div>
                  <Label className="text-xs font-semibold text-muted-foreground uppercase">
                    Country
                  </Label>
                  <Select
                    value={form.country}
                    onValueChange={(v) => setForm({ ...form, country: v })}
                  >
                    <SelectTrigger className="mt-1.5 h-11">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {COUNTRIES.map((c) => (
                        <SelectItem key={c.code} value={c.code}>
                          {c.name}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>
                <Field
                  icon={Mail}
                  label="Email"
                  type="email"
                  value={form.email}
                  onChange={(v: string) => setForm({ ...form, email: v })}
                  placeholder="you@email.com"
                />
                <Field
                  icon={Lock}
                  label="Password"
                  type="password"
                  value={form.password}
                  onChange={(v: string) => setForm({ ...form, password: v })}
                  placeholder="Create a password"
                />
                <p className="text-xs text-muted-foreground">{PASSWORD_RULE}</p>
                <Button
                  type="submit"
                  size="lg"
                  disabled={busy}
                  className="w-full rounded-full bg-secondary hover:bg-secondary/90 font-semibold"
                >
                  {busy && <Loader2 className="w-4 h-4 mr-2 animate-spin" />}
                  Create Account
                </Button>
              </form>
            )}

            {step === "forgot" && (
              <div className="space-y-4">
                <Field
                  icon={Mail}
                  label="Email"
                  type="email"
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
                  Send Reset Link
                </Button>
              </div>
            )}

          </Card>

          <div className="text-center mt-5 text-sm">
            {step === "login" && (
              <>
                New to Lylac?{" "}
                <button
                  onClick={() => setStep("signup")}
                  className="text-primary font-bold"
                >
                  Create account
                </button>
              </>
            )}
            {step === "signup" && (
              <>
                Have an account?{" "}
                <button
                  onClick={() => setStep("login")}
                  className="text-primary font-bold"
                >
                  Sign in
                </button>
              </>
            )}
            {step === "forgot" && (
              <button
                onClick={() => setStep("login")}
                className="text-primary font-bold"
              >
                Back to login
              </button>
            )}
          </div>

          <div className="mt-6 flex items-center justify-center gap-4 text-[11px] text-muted-foreground">
            <span className="flex items-center gap-1">
              <ShieldCheck className="w-3 h-3" /> Verified pharmacies
            </span>
            <span className="flex items-center gap-1">
              <Sparkles className="w-3 h-3" /> 15-min delivery
            </span>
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
}: {
  icon: LucideIcon;
  label: string;
  value: string;
  onChange: (value: string) => void;
  placeholder?: string;
  type?: string;
}) {
  return (
    <div>
      <Label className="text-xs font-semibold text-muted-foreground uppercase">
        {label}
      </Label>
      <div className="relative mt-1.5">
        <Icon className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
        <Input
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
