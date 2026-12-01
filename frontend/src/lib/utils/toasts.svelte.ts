export type ToastAction = { label: string; href: string };
export type ToastItem = {
  id: number;
  message: string;
  tone: "success" | "error";
  action?: ToastAction;
};

export const MAX_TOASTS = 3;
const SUCCESS_MS = 4000;
const ACTION_MS = 8000;

// Only call show from the browser: on the server this module is shared between requests.
let next = 0;
const items: ToastItem[] = $state([]);

export const toasts = {
  get items() {
    return items;
  },
  show(
    message: string | undefined,
    options: { tone?: ToastItem["tone"]; action?: ToastAction } = {}
  ) {
    if (!message) return;
    const tone = options.tone ?? "success";
    const existing = items.findIndex((item) => item.message === message && item.tone === tone);
    if (existing !== -1) items.splice(existing, 1);
    const id = ++next;
    items.push({ id, message, tone, action: options.action });
    while (items.length > MAX_TOASTS) items.shift();
    if (tone === "success") {
      setTimeout(() => toasts.dismiss(id), options.action ? ACTION_MS : SUCCESS_MS);
    }
  },
  error(message: string | undefined) {
    toasts.show(message, { tone: "error" });
  },
  clearErrors() {
    for (let index = items.length - 1; index >= 0; index--) {
      if (items[index].tone === "error") items.splice(index, 1);
    }
  },
  dismiss(id: number) {
    const index = items.findIndex((item) => item.id === id);
    if (index !== -1) items.splice(index, 1);
  }
};
