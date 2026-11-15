import { Component, Input } from '@angular/core';
import { LifebuoyComponent } from './logo.component';

@Component({
  selector: 'app-empty-state',
  standalone: true,
  imports: [LifebuoyComponent],
  template: `
    <div class="empty card">
      <app-lifebuoy [size]="56" outline="#8aa3af" />
      <h3>{{ title }}</h3>
      <p class="muted">{{ text }}</p>
      <div class="actions"><ng-content /></div>
    </div>`,
  styles: [`
    .empty { display: grid; justify-items: center; text-align: center; padding: 3rem 1.5rem; gap: .25rem; border-style: dashed; box-shadow: none; }
    .empty h3 { margin: .75rem 0 0; }
    .empty p { max-width: 44ch; margin: 0 0 1rem; }
    .actions { display: flex; flex-wrap: wrap; gap: .75rem; justify-content: center; }
  `]
})
export class EmptyStateComponent {
  @Input({ required: true }) title = '';
  @Input({ required: true }) text = '';
}
