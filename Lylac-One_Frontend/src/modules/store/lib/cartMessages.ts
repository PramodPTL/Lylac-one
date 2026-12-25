import { errorMessage } from "@/modules/cart/lib/cartEngine";

/** The message when a quantity change fails; the line goes back to the backend's quantity. */
export const failedChangeMessage = (name: string, error: unknown) =>
  `${name} could not be updated. ${errorMessage(error, "Please try again.")}`;
