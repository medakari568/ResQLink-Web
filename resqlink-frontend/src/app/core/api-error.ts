import { HttpErrorResponse } from '@angular/common/http';

const SERVICE_PORT: Record<'request' | 'offer' | 'auth', string> = {
  request: '8080',
  offer: '8081',
  auth: '8082'
};

const GENERIC_HTTP_PHRASES = new Set([
  'bad request',
  'unauthorized',
  'forbidden',
  'not found',
  'conflict',
  'internal server error',
  'no message available'
]);

function extractServerMessage(err: HttpErrorResponse): string | null {
  if (typeof err.error === 'string') {
    const trimmed = err.error.trim();
    if (trimmed && !trimmed.startsWith('<')) return trimmed;
    return null;
  }

  if (err.error && typeof err.error === 'object') {
    const body = err.error as Record<string, unknown>;
    for (const key of ['message', 'detail', 'error']) {
      const value = body[key];
      if (typeof value === 'string') {
        const trimmed = value.trim();
        if (trimmed && !GENERIC_HTTP_PHRASES.has(trimmed.toLowerCase())) {
          return trimmed;
        }
      }
    }
    const fieldErrors = body['errors'];
    if (Array.isArray(fieldErrors) && fieldErrors.length > 0) {
      const first = fieldErrors[0];
      if (typeof first === 'string' && first.trim()) return first.trim();
      if (first && typeof first === 'object') {
        const msg = (first as Record<string, unknown>)['defaultMessage']
          ?? (first as Record<string, unknown>)['message'];
        if (typeof msg === 'string' && msg.trim()) return msg.trim();
      }
    }
  }
  return null;
}

/** Turns an HTTP failure into a message a person can act on. */
export function describeError(
  err: unknown,
  service: 'request' | 'offer' | 'auth' = 'request'
): string {
  if (!(err instanceof HttpErrorResponse)) {
    return 'Something unexpected happened. Please try again.';
  }
  const port = SERVICE_PORT[service];
  if (err.status === 0) {
    return `The ${service} service is not reachable. Start it on port ${port}, then retry.`;
  }

  if (err.status >= 400 && err.status < 500) {
    const serverMessage = extractServerMessage(err);
    if (serverMessage) return serverMessage;
  }

  switch (err.status) {
    case 400:
      return 'Some information is not valid. Check the form and try again.';
    case 401:
      return 'Invalid credentials or expired session. Please sign in again.';
    case 403:
      return 'You do not have permission to perform this action.';
    case 404:
      return 'This item no longer exists.';
    case 409:
      return 'This action conflicts with existing information.';
    default:
      return 'The server could not complete this action. Please try again.';
  }
}
