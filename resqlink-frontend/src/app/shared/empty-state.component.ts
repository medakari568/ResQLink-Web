import { Component, Input } from '@angular/core';
import { LifebuoyComponent } from './logo.component';

@Component({
  selector: 'app-empty-state',
  standalone: true,
  imports: [LifebuoyComponent],
  template: `
    <div class="empty">
      <div class="emblem" aria-hidden="true">
        <app-lifebuoy [size]="44" outline="#526773" />
      </div>
      <h3>{{ title }}</h3>
      <p class="muted">{{ text }}</p>
      <div class="actions"><ng-content /></div>
    </div>`,
  styles: [`
    .empty {
      display: grid;
      justify-items: center;
      text-align: center;
      padding: clamp(2.4rem, 5vw, 3.5rem) 1.5rem;
      gap: 0.35rem;
      background: var(--surface-alt);
      border: 1.5px dashed var(--line);
      border-radius: var(--radius-card);
    }
    .emblem {
      width: 76px;
      height: 76px;
      border-radius: 22px;
      background: var(--surface);
      border: 1px solid var(--line);
      box-shadow: var(--shadow-sm);
      display: grid;
      place-items: center;
      margin-bottom: 0.65rem;
    }
    .empty h3 {
      margin: 0;
      font-size: 1.28rem;
      color: var(--ink);
    }
    .empty p {
      max-width: 44ch;
      margin: 0.15rem 0 0;
      line-height: 1.58;
    }
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
      justify-content: center;
      margin-top: 1.15rem;
    }
    .actions:empty { display: none; }
  `]
})
export class EmptyStateComponent {
  @Input({ required: true }) title = '';
  @Input({ required: true }) text = '';
}
