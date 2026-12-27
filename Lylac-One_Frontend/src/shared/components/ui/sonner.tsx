"use client";
import { useDocumentTheme } from "@/hooks/useDocumentTheme"
import { Toaster as Sonner } from "sonner"
import { useT } from "@/i18n/LanguageProvider"

const Toaster = ({
  ...props
}) => {
  // The storefront sets its theme with a class on the root element, not next-themes (plan module 7.4).
  const theme = useDocumentTheme()
  const t = useT()

  return (
    <Sonner
      theme={theme}
      containerAriaLabel={t("Notifications")}
      className="toaster group"
      toastOptions={{
        classNames: {
          toast:
            "group toast group-[.toaster]:bg-background group-[.toaster]:text-foreground group-[.toaster]:border-border group-[.toaster]:shadow-lg",
          description: "group-[.toast]:text-muted-foreground",
          actionButton:
            "group-[.toast]:bg-primary group-[.toast]:text-primary-foreground",
          cancelButton:
            "group-[.toast]:bg-muted group-[.toast]:text-muted-foreground",
        },
      }}
      {...props} />
  );
}

export { Toaster }
