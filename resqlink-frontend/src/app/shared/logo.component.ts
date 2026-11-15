import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-lifebuoy',
  standalone: true,
  template: `
    <svg [attr.width]="size" [attr.height]="size" viewBox="0 0 48 48" aria-hidden="true">
      <circle cx="24" cy="24" r="14" fill="none" stroke="#fff" stroke-width="12"/>
      <circle cx="24" cy="24" r="14" fill="none" stroke="#cf3027" stroke-width="12" stroke-dasharray="10.99 10.99"/>
      <circle cx="24" cy="24" r="20" fill="none" [attr.stroke]="outline" stroke-width="2"/>
      <circle cx="24" cy="24" r="8" fill="none" [attr.stroke]="outline" stroke-width="2"/>
    </svg>`,
  styles: [`:host { display: inline-flex; line-height: 0; }`]
})
export class LifebuoyComponent {
  @Input() size = 36;
  @Input() outline = '#0c2a38';
}
