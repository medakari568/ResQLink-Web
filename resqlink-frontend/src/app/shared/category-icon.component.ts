import { Component, Input } from '@angular/core';
import { RequestCategory, categoryMeta } from '../core/models';

@Component({
  selector: 'app-category-icon',
  standalone: true,
  template: `
    <span class="chip" [style.background]="meta.tint" [style.color]="meta.color"
          [style.width.px]="size" [style.height.px]="size" aria-hidden="true">
      <svg [attr.width]="size * 0.52" [attr.height]="size * 0.52" viewBox="0 0 24 24" fill="none"
           stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <path [attr.d]="meta.icon"/>
      </svg>
    </span>`,
  styles: [`.chip { display: inline-grid; place-items: center; border-radius: 14px; flex: none; }`]
})
export class CategoryIconComponent {
  @Input({ required: true }) category!: RequestCategory;
  @Input() size = 44;
  get meta() { return categoryMeta(this.category); }
}
