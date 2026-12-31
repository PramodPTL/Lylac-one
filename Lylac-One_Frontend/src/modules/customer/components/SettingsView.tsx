'use client';
import { useState } from 'react';
import { useAuth } from '@/modules/auth/hooks/useAuth';
import { AccountSummary, ChangePasswordForm, DeleteAccountCard, PersonalInfoForm } from './AccountForms';
import { ArrowLeft, Bell, Lock, Globe, Sun, Monitor, MapPin, ShieldCheck, Smartphone, Trash2, LogOut, User, Key, ChevronRight, Eye, Fingerprint } from 'lucide-react';
import { Card } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Switch } from '@/components/ui/switch';
import { CommunicationPreferences } from '@/modules/notifications/components/CommunicationPreferences';
import { Label } from '@/components/ui/label';
import { RadioGroup, RadioGroupItem } from '@/components/ui/radio-group';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import type { Navigate } from '@/lib/appNav';
import { previewScreensOn } from '@/lib/previewScreens';
import type { LucideIcon } from 'lucide-react';
import { THEMES, asThemeChoice, type ThemeChoice } from '@/shared/theme/themes';
import { ThemeSwatch } from '@/shared/theme/ThemeSwatch';
import { useT } from "@/i18n/LanguageProvider";
import { LANGUAGES } from "@/i18n/languages";
import { useChooseLanguage } from "@/i18n/LanguageSelect";

type SettingsSectionId =
  | 'account'
  | 'personal'
  | 'password'
  | 'language'
  | 'theme'
  | 'notifications'
  | 'location'
  | 'privacy'
  | 'security'
  | 'devices'
  | 'delete'
  | 'logout';

const WORKING_SECTIONS: ReadonlySet<SettingsSectionId> = new Set(['account', 'personal', 'password', 'language', 'theme', 'notifications', 'delete', 'logout']);

interface ThemeProps {
  theme: ThemeChoice;
  setTheme: (theme: ThemeChoice) => void;
}

export function SettingsView({ onBack, theme, setTheme }: ThemeProps & { onBack: () => void; onNavigate?: Navigate }) {
  const t = useT();
  const [section, setSection] = useState<Exclude<SettingsSectionId, 'logout'> | null>(null);
  const { logout } = useAuth();
  const sections: { id: SettingsSectionId; label: string; icon: LucideIcon; sub: string; danger?: boolean }[] = [
    { id: 'account', label: t("Account Settings"), icon: User, sub: t("Manage your Lylac account") },
    { id: 'personal', label: t("Personal Information"), icon: User, sub: t("Name, phone, gender") },
    { id: 'password', label: t("Change Password"), icon: Key, sub: t("Update your password") },
    { id: 'language', label: t("Language"), icon: Globe, sub: LANGUAGES.find((language) => language.code === t.language)?.name ?? '' },
    { id: 'theme', label: t("Theme"), icon: Sun, sub: theme === 'system' ? t("System") : t(THEMES.find((item) => item.id === theme)?.name ?? "Light") },
    { id: 'notifications', label: t("Notification Preferences"), icon: Bell, sub: t("Offers and news by e-mail") },
    { id: 'location', label: "Location Preferences", icon: MapPin, sub: "Delivery radius, address" },
    { id: 'privacy', label: "Privacy Settings", icon: Eye, sub: "Data sharing, ads" },
    { id: 'security', label: "Security Settings", icon: ShieldCheck, sub: '2FA, biometrics' },
    { id: 'devices', label: "Connected Devices", icon: Smartphone, sub: '3 devices' },
    { id: 'delete', label: t("Delete Account"), icon: Trash2, sub: t("Permanently remove data"), danger: true },
    { id: 'logout', label: t("Logout"), icon: LogOut, sub: t("Sign out of Lylac-One"), danger: true },
  ];

  // Only these sections work. The rest hold sample data and switches that save nothing, so
  // they stay hidden like the other preview screens (plan module 7.1).
  const shown = previewScreensOn() ? sections : sections.filter((s) => WORKING_SECTIONS.has(s.id));

  if (section) return <SettingsSection id={section} onBack={() => setSection(null)} theme={theme} setTheme={setTheme} />;

  return (
    <div className="pb-24 md:pb-8">
      <Header title={t("Settings")} onBack={onBack} />
      <div className="container py-4 max-w-2xl">
        <Card className="divide-y divide-border overflow-hidden">
          {shown.map((s) => {
            const I = s.icon;
            return (
              <button key={s.id} onClick={() => s.id === 'logout' ? logout() : setSection(s.id)} className={`w-full flex items-center gap-3 p-4 hover:bg-muted/50 text-left ${s.danger ? 'text-destructive' : ''}`}>
                <div className={`w-9 h-9 rounded-lg flex items-center justify-center ${s.danger ? 'bg-destructive/10 text-destructive' : 'bg-accent text-primary'}`}>
                  <I className="w-4 h-4" />
                </div>
                <div className="flex-1 min-w-0">
                  <div className="font-medium text-sm">{s.label}</div>
                  <div className="text-xs text-muted-foreground">{s.sub}</div>
                </div>
                <ChevronRight className="w-4 h-4 text-muted-foreground" />
              </button>
            );
          })}
        </Card>
      </div>
    </div>
  );
}

function SettingsSection({ id, onBack, theme, setTheme }: ThemeProps & { id: Exclude<SettingsSectionId, 'logout'>; onBack: () => void }) {
  const t = useT();
  const chooseLanguage = useChooseLanguage();
  const titles: Record<Exclude<SettingsSectionId, 'logout'>, string> = { account: t("Account Settings"), personal: t("Personal Information"), password: t("Change Password"), language: t("Language"), theme: t("Theme"), notifications: t("Notification Preferences"), location: "Location Preferences", privacy: "Privacy Settings", security: "Security Settings", devices: "Connected Devices", delete: t("Delete Account") };
  return (
    <div className="pb-24 md:pb-8">
      <Header title={titles[id]} onBack={onBack} />
      <div className="container py-4 max-w-2xl">
        {id === 'theme' && (
          <Card className="p-5">
            <RadioGroup value={theme} onValueChange={(value) => setTheme(asThemeChoice(value))} className="space-y-2" aria-label={t("Theme")}>
              <label className={`flex items-center gap-3 p-3 rounded-xl border-2 cursor-pointer ${theme === 'system' ? 'border-primary bg-accent' : 'border-border'}`}>
                <RadioGroupItem value="system" />
                <Monitor className="w-5 h-5 text-primary" aria-hidden />
                <div className="flex-1"><div className="font-semibold">{t("System")}</div><div className="text-xs text-muted-foreground">{t("Match device setting")}</div></div>
              </label>
              {THEMES.map((item) => (
                <label key={item.id} className={`flex items-center gap-3 p-3 rounded-xl border-2 cursor-pointer ${theme === item.id ? 'border-primary bg-accent' : 'border-border'}`}>
                  <RadioGroupItem value={item.id} />
                  <ThemeSwatch id={item.id} />
                  <div className="flex-1 font-semibold">{t(item.name)}</div>
                </label>
              ))}
            </RadioGroup>
          </Card>
        )}
        {id === 'personal' && <PersonalInfoForm />}
        {id === 'password' && <ChangePasswordForm />}
        {id === 'language' && (
          <Card className="p-5">
            <RadioGroup value={t.language} onValueChange={chooseLanguage} className="space-y-2">
              {LANGUAGES.map((language) => (
                <label key={language.code} className={`flex items-center gap-3 p-3 rounded-xl border-2 cursor-pointer ${t.language === language.code ? 'border-primary bg-accent' : 'border-border'}`}>
                  <RadioGroupItem value={language.code} />
                  <span className="font-medium" lang={language.code}>{language.name}</span>
                </label>
              ))}
            </RadioGroup>
          </Card>
        )}
        {id === 'notifications' && <CommunicationPreferences />}
        {id === 'location' && (
          <Card className="p-5 space-y-4">
            <div>
              <Label className="text-xs font-semibold uppercase">Default Delivery Address</Label>
              <div className="mt-1.5 p-3 rounded-xl bg-muted"><div className="font-semibold text-sm">Home</div><div className="text-xs text-muted-foreground">Flat 302, Skyline Apartments, MG Road, Bengaluru</div></div>
            </div>
            <div>
              <Label className="text-xs font-semibold uppercase">Delivery Radius</Label>
              <Select defaultValue="5"><SelectTrigger className="mt-1.5 h-11"><SelectValue /></SelectTrigger><SelectContent>{[2,3,5,10,15].map((k) => <SelectItem key={k} value={String(k)}>{k} km</SelectItem>)}</SelectContent></Select>
            </div>
            <ToggleRow label="Use GPS location" sub="Auto-detect nearest pharmacies" defaultChecked />
          </Card>
        )}
        {id === 'privacy' && (
          <Card className="p-5 space-y-3">
            <ToggleRow label="Personalized Ads" sub="See offers based on activity" defaultChecked />
            <ToggleRow label="Share Analytics" sub="Help us improve Lylac" defaultChecked />
            <ToggleRow label="Show Profile to Doctors" sub="For consultations" />
            <ToggleRow label="Two-way Sync with Health Apps" sub="Google Fit, Apple Health" />
          </Card>
        )}
        {id === 'security' && (
          <Card className="p-5 space-y-3">
            <ToggleRow icon={Fingerprint} label="Biometric Login" sub="Use fingerprint / face ID" defaultChecked />
            <ToggleRow icon={ShieldCheck} label="Two-Factor Authentication" sub="Extra security layer" />
            <ToggleRow icon={Lock} label="App Lock" sub="Require PIN to open app" defaultChecked />
            <Button variant="outline" className="w-full rounded-full">View Login Activity</Button>
          </Card>
        )}
        {id === 'devices' && (
          <Card className="divide-y divide-border overflow-hidden">
            {[
              { d: 'iPhone 15 Pro', o: 'iOS 18', last: "Active now", current: true },
              { d: "MacBook Air", o: "Chrome • macOS", last: "2 hours ago" },
              { d: "Samsung Galaxy", o: "Android 14", last: "3 days ago" },
            ].map((d) => (
              <div key={d.d} className="flex items-center gap-3 p-4">
                <div className="w-10 h-10 rounded-lg bg-accent text-primary flex items-center justify-center"><Smartphone className="w-4 h-4" /></div>
                <div className="flex-1">
                  <div className="font-medium text-sm flex items-center gap-2">{d.d} {d.current && <span className="text-[10px] px-2 py-0.5 rounded-full bg-success/20 text-success font-bold">This device</span>}</div>
                  <div className="text-xs text-muted-foreground">{d.o} • {d.last}</div>
                </div>
                {!d.current && <button className="text-xs text-destructive font-semibold">Revoke</button>}
              </div>
            ))}
          </Card>
        )}
        {id === 'account' && <AccountSummary />}
        {id === 'delete' && <DeleteAccountCard />}
      </div>
    </div>
  );
}

function ToggleRow({ icon: Icon, label, sub, defaultChecked }: { icon?: React.ElementType; label: string; sub: string; defaultChecked?: boolean }) {
  const [on, setOn] = useState(!!defaultChecked);
  return (
    <div className="flex items-center gap-3 py-2">
      {Icon && <div className="w-9 h-9 rounded-lg bg-accent text-primary flex items-center justify-center"><Icon className="w-4 h-4" /></div>}
      <div className="flex-1">
        <div className="font-medium text-sm">{label}</div>
        {sub && <div className="text-xs text-muted-foreground">{sub}</div>}
      </div>
      <Switch checked={on} onCheckedChange={setOn} />
    </div>
  );
}

export function Header({ title, onBack, right }: { title: string; onBack: () => void; right?: React.ReactNode }) {
  const t = useT();
  return (
    <div className="sticky top-0 z-30 bg-background/95 backdrop-blur-sm border-b border-border">
      <div className="container flex items-center gap-2 py-3">
        <button aria-label={t("Back")} onClick={onBack} className="p-2 -ml-2 rounded-full hover:bg-muted"><ArrowLeft className="w-5 h-5" /></button>
        <h1 className="text-lg font-bold flex-1">{title}</h1>
        {right}
      </div>
    </div>
  );
}
