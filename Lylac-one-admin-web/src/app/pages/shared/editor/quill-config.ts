/**
 * Rich-text editor (ngx-quill) configuration shared by the admin forms.
 * Replaces the former summernote toolbars. `buildQuillModules` returns the
 * `[modules]` input for `<quill-editor>`; pass `onGallery` to make the image
 * button open the store image gallery instead of inserting a local file.
 */
export const QUILL_TOOLBAR = [
  ['bold', 'italic', 'underline', 'strike'],
  [{ script: 'sub' }, { script: 'super' }],
  [{ font: [] }, { size: ['small', false, 'large', 'huge'] }],
  [{ color: [] }, { background: [] }],
  [{ header: [1, 2, 3, 4, 5, 6, false] }],
  [{ list: 'ordered' }, { list: 'bullet' }, { align: [] }],
  ['link', 'image', 'video'],
  ['clean'],
];

export type QuillGalleryHandler = (insert: (url: string) => void) => void;

export function buildQuillModules(onGallery?: QuillGalleryHandler): any {
  const toolbar: any = { container: QUILL_TOOLBAR };
  if (onGallery) {
    toolbar.handlers = {
      image(this: any) {
        const quill = this.quill;
        const range = quill.getSelection(true);
        onGallery((url: string) => {
          const index = range ? range.index : quill.getLength();
          quill.insertEmbed(index, 'image', url, 'user');
        });
      },
    };
  }
  return { toolbar };
}
