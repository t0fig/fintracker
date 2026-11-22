import { getTransactions, importCsv, removeTransaction } from "$lib/utils/transactionRequests";
import { getAccessToken } from "$lib/utils/requestHelpers";
import { parseApiError } from "$lib/utils/apiError";
import { toWireDate } from "$lib/utils/dates";
import { getTags } from "$lib/utils/tagRequests";
import type { Actions, PageServerLoad } from "./$types";
import { redirect } from "@sveltejs/kit";

export const load: PageServerLoad = async (event) => {
  const session = await event.locals.auth();
  const access_token = getAccessToken(session);
  try {
    return {
      transactions: await getTransactions("", access_token),
      tags: await getTags(access_token)
    };
  } catch (e) {
    return {
      errorMsg:
        "Unexpected error occurred while loading data. Please try again and refresh page if needed. You might need to logout and login again."
    };
  }
};

export const actions: Actions = {
  add: async (event) => {
    const session = await event.locals.auth();
    if (!session) {
      redirect(302, "/");
    }
    redirect(302, "/transactions/add");
  },
  remove: async (event) => {
    const session = await event.locals.auth();
    const access_token = getAccessToken(session);
    const id = (await event.request.formData()).get("id");
    if (!id) {
      return {
        errorMsg:
          "Unexpected error occurred while switching accounts. Please try again and refresh page if needed."
      };
    }
    try {
      const res = await removeTransaction(id.toString(), access_token);
      if (res.status !== 200) {
        const text = await res.text();
        return { errorMsg: parseApiError(text) };
      }
    } catch (e) {
      return {
        errorMsg:
          "Unexpected error occurred while removing transaction. Please try again and refresh page if needed."
      };
    }
    return {
      errorMsg: undefined
    };
  },
  filter: async (event) => {
    const session = await event.locals.auth();
    const access_token = getAccessToken(session);
    const formData = await event.request.formData();
    formData.set("start", toWireDate(formData.get("start")?.toString()) || "");
    formData.set("end", toWireDate(formData.get("end")?.toString()) || "");
    if (formData.get("category") === "2") formData.set("category", "");
    const query = new URLSearchParams(
      [...formData]
        .filter((e) => !["encrypted", "encryptedToggle"].includes(e[0]))
        .map((e) => [e[0], e[1].toString()])
    ).toString();
    try {
      const transactions = await getTransactions(query, access_token);
      return {
        filteredTransactions: transactions,
        reset: true,
        errorMsg: undefined
      };
    } catch (e) {
      return {
        errorMsg:
          "Unexpected error occurred while filtering transactions. Please try again and refresh page if needed."
      };
    }
  },
  modify: async (event) => {
    const session = await event.locals.auth();
    if (!session) {
      redirect(302, "/");
    }
    const id = (await event.request.formData()).get("id");
    if (!id) {
      return {
        errorMsg:
          "Unexpected error occurred while switching accounts. Please try again and refresh page if needed."
      };
    }
    redirect(302, `/transactions/modify/${id}`);
  },
  csvImport: async (event) => {
    const session = await event.locals.auth();
    if (!session) {
      redirect(302, "/");
    }
    const access_token = getAccessToken(session);
    const formData = await event.request.formData();
    const file = formData.get("file") as File;
    const encrypted = formData.get("encrypted") === "true";
    const password = formData.get("password");
    let query = "";
    if (!file.size && file.name === "") {
      return {
        errorMsg: "File with csv data is missing!"
      };
    }
    if (encrypted) {
      if (!password) {
        return {
          errorMsg: "You should provide a password if you want to encrypt the file!"
        };
      }
      query = new URLSearchParams([
        ["encrypted", "true"],
        ["password", password.toString()]
      ]).toString();
    }
    const body = new FormData();
    body.append("file", file);
    try {
      const res = await importCsv(query, body, access_token);
      if (res.status !== 200) {
        const text = await res.text();
        return { errorMsg: parseApiError(text) };
      }
    } catch (e) {
      return {
        errorMsg:
          "Unexpected error occurred while uploading file. Please try again and refresh page if needed."
      };
    }
    return {
      errorMsg: undefined
    };
  },
  reset: async () => {
    return {
      filteredTransactions: undefined,
      reset: true,
      errorMsg: undefined
    };
  }
};
