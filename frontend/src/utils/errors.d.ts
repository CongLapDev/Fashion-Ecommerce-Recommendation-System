export const ERROR_MESSAGES: Readonly<Record<string, string>>

export function getErrorMessage(error: unknown): string

export function getFieldErrors(error: unknown): Record<string, string>
