import { HttpErrorResponse } from '@angular/common/http';

/** Turns an HTTP failure into a message a person can act on. */
export function describeError(err: unknown, service: 'request' | 'offer' = 'request'): string {
  if (!(err instanceof HttpErrorResponse)) {
    return 'Something unexpected happened. Please try again.';
  }
  const port = service === 'request' ? '8080' : '8081';
  switch (err.status) {
    case 0:
      return `The ${service} service is not reachable. Start it on port ${port}, then retry.`;
    case 400:
      return 'Some information is not valid. Check the form and try again.';
    case 404:
      return 'This item no longer exists.';
    default:
      return 'The server could not complete this action. Please try again.';
  }
}
