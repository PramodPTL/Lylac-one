import type { Step } from "../content/howItWorks";

/** Numbered steps, side by side on a wide screen. */
export function StepList({ steps, columns = 4 }: { steps: Step[]; columns?: 3 | 4 }) {
  return (
    <ol className={`grid gap-6 ${columns === 3 ? "md:grid-cols-3" : "sm:grid-cols-2 lg:grid-cols-4"}`}>
      {steps.map((step, index) => (
        <li key={step.title}>
          <span aria-hidden className="flex h-10 w-10 items-center justify-center rounded-full bg-primary font-bold text-primary-foreground">
            {index + 1}
          </span>
          <h3 className="mt-3 text-lg font-semibold">{step.title}</h3>
          <p className="mt-1 text-muted-foreground">{step.text}</p>
        </li>
      ))}
    </ol>
  );
}
