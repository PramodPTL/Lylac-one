'use client';

import { AlertTriangle, Loader2, PackageSearch } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useT } from "@/i18n/LanguageProvider";

type StoreStateProps = {
  kind: 'loading' | 'empty' | 'error';
  title: string;
  detail?: string;
  theme?: { primary?: string; accent?: string; panel?: string; onPrimary?: string };
  onRetry?: () => void;
  action?: { label: string; onClick: () => void };
};

// One look for loading, empty and error on every store page (plan module 4.6), so an
// outage shows a retry and an empty list says so instead of showing sample data.
export function StoreState({ kind, title, detail, theme, onRetry, action }: StoreStateProps) {
  const t = useT();
  const Icon = kind === 'loading' ? Loader2 : kind === 'error' ? AlertTriangle : PackageSearch;
  return (
    <div
      role={kind === 'error' ? 'alert' : 'status'}
      aria-live="polite"
      className="rounded-2xl p-8 text-center"
      style={{ background: theme?.panel ?? theme?.accent }}
    >
      <Icon
        className={`w-8 h-8 mx-auto mb-3 ${kind === 'loading' ? 'animate-spin' : ''}`}
        style={{ color: theme?.primary }}
      />
      <p className="font-semibold">{title}</p>
      {detail && <p className="text-sm text-muted-foreground mt-1">{detail}</p>}
      {(onRetry || action) && (
        <div className="mt-4 flex justify-center gap-2">
          {kind === 'error' && onRetry && (
            <Button onClick={onRetry} style={{ background: theme?.primary, color: theme?.onPrimary }} className="text-white">
              {t("Try again")}
            </Button>
          )}
          {action && (
            <Button variant="outline" onClick={action.onClick}>
              {action.label}
            </Button>
          )}
        </div>
      )}
    </div>
  );
}
