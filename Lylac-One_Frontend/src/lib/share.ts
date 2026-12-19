/** Shares a page with the device's share sheet, else copies its link. */
export async function shareLink(title: string, url: string): Promise<"shared" | "copied" | "failed"> {
  try {
    if (typeof navigator.share === "function") {
      await navigator.share({ title, url });
      return "shared";
    }
    await navigator.clipboard.writeText(url);
    return "copied";
  } catch (error) {
    // Closing the share sheet is not a failure.
    return (error as { name?: string })?.name === "AbortError" ? "shared" : "failed";
  }
}
