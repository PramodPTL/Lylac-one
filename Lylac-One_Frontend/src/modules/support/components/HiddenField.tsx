/**
 * A field people never see and programs often fill in. The API answers as usual and saves nothing
 * when it has a value. It is off the screen rather than `hidden`, because programs skip hidden fields.
 */
export function HiddenField({ value, onChange }: { value: string; onChange: (value: string) => void }) {
  return (
    <div aria-hidden="true" className="absolute -left-[9999px] h-px w-px overflow-hidden">
      <label>
        Website
        <input type="text" name="website" tabIndex={-1} autoComplete="off" value={value} onChange={(event) => onChange(event.target.value)} />
      </label>
    </div>
  );
}
