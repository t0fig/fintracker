export type ToastItem = { id: number; message: string };

// Only call show from the browser: on the server this module is shared between requests.
let next = 0;
const items: ToastItem[] = $state([]);

export const toasts = {
  get items() {
    return items;
  },
  show(message: string | undefined) {
    if (!message) return;
    const id = ++next;
    items.push({ id, message });
    setTimeout(() => toasts.dismiss(id), 4000);
  },
  dismiss(id: number) {
    const index = items.findIndex((item) => item.id === id);
    if (index !== -1) items.splice(index, 1);
  }
};
