import { errorMessage } from "@/modules/cart/lib/cartEngine";
import { english, type Translate } from "@/i18n/translate";

/** The message when a quantity change fails; the line goes back to the backend's quantity. */
export const failedChangeMessage = (name: string, error: unknown, t: Translate = english) =>
  `${t("{name} could not be updated.", { name })} ${t(errorMessage(error, "Please try again."))}`;
