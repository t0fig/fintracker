import type { SubmitFunction } from "$app/forms";
import { tick } from "svelte";

export const MESSAGES_ID = "form-messages";

type Errors = { field: string; message: string }[] | undefined;

export const fieldError = (errors: Errors, field: string): string | undefined =>
  errors?.find((error) => error.field === field)?.message;

export const createForm = (
  options: { confirm?: string; reset?: boolean; onSuccess?: () => void } = {}
) => {
  let pending = $state(false);

  const enhance: SubmitFunction = ({ cancel, formElement }) => {
    const question = formElement.dataset.confirm ?? options.confirm;
    if (question && !window.confirm(question)) {
      cancel();
      return;
    }
    pending = true;
    return async ({ result, update }) => {
      await update({ reset: result.type === "success" && options.reset !== false });
      pending = false;
      if (result.type === "success") options.onSuccess?.();
      await tick();
      document.getElementById(MESSAGES_ID)?.focus();
    };
  };

  return {
    get pending() {
      return pending;
    },
    enhance
  };
};
