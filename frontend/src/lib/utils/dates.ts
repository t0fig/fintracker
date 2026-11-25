export const formatDate = (iso?: string): string => (iso ? iso.split("-").reverse().join(".") : "");
