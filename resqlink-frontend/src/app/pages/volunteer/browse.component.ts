import { Component, ElementRef, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Subscription, debounceTime } from 'rxjs';
import { describeError } from '../../core/api-error';
import { todayIso } from '../../core/date-utils';
import { AssistanceRequest, CATEGORIES, RequestCategory } from '../../core/models';
import { MotionService, MotionSession } from '../../core/motion.service';
import { RequestApi } from '../../core/request.service';
import { CardSkeletonsComponent } from '../../shared/card-skeleton.component';
import { EmptyStateComponent } from '../../shared/empty-state.component';
import { RequestCardComponent } from '../../shared/request-card.component';

@Component({
  selector: 'app-browse',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, RequestCardComponent, EmptyStateComponent, CardSkeletonsComponent],
  templateUrl: './browse.component.html',
  styleUrl: './browse.component.css'
})
export class BrowseComponent implements OnInit, OnDestroy {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(RequestApi);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly motion = inject(MotionService);
  private readonly host: ElementRef<HTMLElement> = inject(ElementRef);

  readonly categories = CATEGORIES;
  readonly minDate = todayIso();

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly items = signal<AssistanceRequest[]>([]);

  readonly form = this.fb.nonNullable.group({
    category: ['' as RequestCategory | ''],
    location: [''],
    preferredDate: ['']
  });

  private subs = new Subscription();
  private inflight?: Subscription;
  private motionSession: MotionSession | null = null;
  private animateTimer: ReturnType<typeof setTimeout> | null = null;

  get hasFilters(): boolean {
    const v = this.form.getRawValue();
    return !!(v.category || v.location.trim() || v.preferredDate);
  }

  ngOnInit(): void {
    const cat = this.route.snapshot.queryParamMap.get('category') as RequestCategory | null;
    if (cat && CATEGORIES.some(c => c.value === cat)) {
      this.form.controls.category.setValue(cat);
    }
    this.subs.add(this.form.valueChanges.pipe(debounceTime(300)).subscribe(() => {
      this.syncUrl();
      this.load();
    }));
    this.load();
  }

  ngOnDestroy(): void {
    this.subs.unsubscribe();
    this.inflight?.unsubscribe();
    if (this.animateTimer !== null) {
      clearTimeout(this.animateTimer);
      this.animateTimer = null;
    }
    this.motionSession?.destroy();
    this.motionSession = null;
  }

  setCategory(value: RequestCategory | ''): void {
    this.form.controls.category.setValue(value);
  }

  clear(): void {
    this.form.reset({ category: '', location: '', preferredDate: '' });
  }

  load(): void {
    this.inflight?.unsubscribe();
    this.loading.set(true);
    this.error.set(null);
    const v = this.form.getRawValue();
    const source = this.hasFilters ? this.api.filter(v) : this.api.getAvailable();
    this.inflight = source.subscribe({
      next: list => {
        this.items.set([...list].sort((a, b) => a.preferredDate.localeCompare(b.preferredDate)));
        this.loading.set(false);
        this.scheduleCardReveal();
      },
      error: err => {
        this.error.set(describeError(err, 'request'));
        this.loading.set(false);
      }
    });
  }

  private scheduleCardReveal(): void {
    if (this.animateTimer !== null) {
      clearTimeout(this.animateTimer);
    }
    this.animateTimer = setTimeout(() => {
      this.animateTimer = null;
      this.motionSession?.destroy();
      const root = this.host.nativeElement;
      const cards = root.querySelectorAll('.browse-card-item');
      if (!cards.length) return;
      this.motionSession = this.motion.createSession(
        root,
        ({ gsap, mm }) => {
          mm.add('(prefers-reduced-motion: no-preference)', () => {
            gsap.fromTo(
              cards,
              { y: 16, opacity: 0 },
              { y: 0, opacity: 1, duration: 0.4, stagger: 0.045, ease: 'power3.out', clearProps: 'transform,opacity' }
            );
          });
        },
        { smoothScroll: false }
      );
    }, 0);
  }

  private syncUrl(): void {
    const c = this.form.controls.category.value;
    this.router.navigate([], { queryParams: { category: c || null }, queryParamsHandling: 'merge', replaceUrl: true });
  }
}
