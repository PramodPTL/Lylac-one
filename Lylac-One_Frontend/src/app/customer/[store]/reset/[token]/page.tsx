import { ResetPasswordView } from "@/modules/auth/components/ResetPasswordView";

// The backend's reset email links here: https://<store domain>/customer/<STORE>/reset/<token>
// (CustomerFacadeImpl.resetCustomerLink). Plan module 2.5.
export const dynamic = "force-dynamic";

export const metadata = { title: "Set a new password | Lylac One", robots: { index: false } };

type Params = { params: Promise<{ store: string; token: string }> };

export default async function ResetPasswordPage({ params }: Params) {
  const { store, token } = await params;
  return <ResetPasswordView store={decodeURIComponent(store).toUpperCase()} token={decodeURIComponent(token)} />;
}
