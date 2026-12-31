/** The signed-in admin's roles as the browser keeps them; none when they are missing or not readable. */
export const heldRoles = (): Record<string, boolean> => {
  try {
    return JSON.parse(localStorage.getItem('roles')) || {};
  } catch {
    return {};
  }
};
