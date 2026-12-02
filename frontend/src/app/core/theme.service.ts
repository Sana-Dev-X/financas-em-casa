import { Injectable, signal } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly storageKey = 'financas.theme';
  readonly isDark = signal(this.initialTheme());

  constructor() {
    this.apply();
  }

  toggle(): void {
    this.isDark.update(value => !value);
    localStorage.setItem(this.storageKey, this.isDark() ? 'dark' : 'light');
    this.apply();
  }

  private initialTheme(): boolean {
    const saved = localStorage.getItem(this.storageKey);
    return saved ? saved === 'dark' : window.matchMedia('(prefers-color-scheme: dark)').matches;
  }

  private apply(): void {
    document.documentElement.dataset['theme'] = this.isDark() ? 'dark' : 'light';
  }
}
