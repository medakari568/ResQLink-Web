import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ConversationMessage } from './models';

@Injectable({ providedIn: 'root' })
export class MessagingApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/messages/intervention';

  getMessages(interventionId: string, participantKey: string): Observable<ConversationMessage[]> {
    const params = new HttpParams().set('participantKey', participantKey);
    return this.http.get<ConversationMessage[]>(
      `${this.base}/${interventionId}`, { params }
    );
  }

  sendMessage(
    interventionId: string,
    participantKey: string,
    body: string
  ): Observable<ConversationMessage> {
    const params = new HttpParams().set('participantKey', participantKey);
    return this.http.post<ConversationMessage>(
      `${this.base}/${interventionId}`,
      { body },
      { params }
    );
  }
}
