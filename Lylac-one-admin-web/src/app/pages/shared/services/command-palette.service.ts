import { Injectable } from '@angular/core';
import { Subject } from 'rxjs';

/** Lets the header open the command palette, which lives with the side menu it searches. */
@Injectable({ providedIn: 'root' })
export class CommandPaletteService {
  readonly asked$ = new Subject<void>();
}
