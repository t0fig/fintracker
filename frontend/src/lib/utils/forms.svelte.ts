import type { ActionResult, SubmitFunction } from "$app/forms";
import { tick } from "svelte";

export const MESSAGES_ID = "form-messages";

export const dialogForm = <T>(onDone: () => ((location: string) => void) | undefined) => {
  let failure: T | undefined = $state();
  const onResult = (result: ActionResult) => {
    const done = onDone();
    if (!done) return false;
    if (result.type === "redirect") {
      done(result.location);
      return true;
    }
    if (result.type === "failure") {
      failure = result.data as T;
      return true;
    }
    return false;
  };
  return {
    get failure() {
      return failure;
    },
    onResult
  };
};

type Errors = { field: string; message: string }[] | undefined;

export const fieldError = (errors: Errors, field: string): string | undefined =>
  errors?.find((error) => error.field === field)?.message;

export const createForm = (
  options: {
    reset?: boolean;
    onSuccess?: () => void;
    messagesId?: string;
    focusMessages?: boolean;
    onResult?: (result: ActionResult) => boolean;
  } = {}
) => {
  let pending = $state(false);

  const enhance: SubmitFunction = ({ submitter }) => {
    pending = true;
    const submitterLabel = submitter?.getAttribute("aria-label");
    return async ({ result, update }) => {
      const handled = options.onResult?.(result) ?? false;
      if (!handled) await update({ reset: result.type === "success" && options.reset !== false });
      pending = false;
      if (result.type === "success") options.onSuccess?.();
      if (options.focusMessages === false) {
        await tick();
        if (!submitterLabel || document.activeElement !== document.body) return;
        document
          .querySelector<HTMLElement>(`[aria-label="${CSS.escape(submitterLabel)}"]`)
          ?.focus();
        return;
      }
      if (result.type === "redirect") return;
      if (result.type === "success" && !(result.data?.errorMsg || result.data?.errors)) return;
      await tick();
      document.getElementById(options.messagesId ?? MESSAGES_ID)?.focus();
    };
  };

  return {
    get pending() {
      return pending;
    },
    enhance
  };
};
