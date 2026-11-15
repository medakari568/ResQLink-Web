import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, of } from 'rxjs';
import { AssistanceRequest, CATEGORIES, categoryMeta } from '../../core/models';
import { RequestApi } from '../../core/request.service';
import { CategoryIconComponent } from '../../shared/category-icon.component';
import { LifebuoyComponent } from '../../shared/logo.component';

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [RouterLink, DatePipe, LifebuoyComponent, CategoryIconComponent],
  templateUrl: './home.component.html',
  styleUrl: './home.component.css'
})
export class HomeComponent implements OnInit {
  private readonly api = inject(RequestApi);

  readonly categories = CATEGORIES;
  readonly latest = signal<AssistanceRequest | null>(null);

  readonly steps = [
    { title: 'Post your request', text: 'Choose a category, describe what you need, and say where and when.' },
    { title: 'Volunteers offer help', text: 'People nearby read your request and offer their time.' },
    { title: 'You pick someone', text: 'Compare the offers and choose the volunteer you trust.' },
    { title: 'Help arrives', text: 'Your request is marked as assigned and the other offers are closed.' }
  ];

  ngOnInit(): void {
    this.api.getAvailable().pipe(catchError(() => of(null))).subscribe(list => {
      if (!list) return;
      const newest = [...list].sort((a, b) => b.createdAt.localeCompare(a.createdAt))[0];
      this.latest.set(newest ?? null);
    });
  }

  label(c: AssistanceRequest['category']): string { return categoryMeta(c).label; }
}
