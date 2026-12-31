import { askOpeningItc } from './opening-itc';

describe('askOpeningItc', () => {
  const translate = { instant: (k: string) => k } as any;

  it('asks for each tax head and rounds to the paisa', () => {
    const answers = ['1.005', '1', ''];
    spyOn(window, 'prompt').and.callFake(() => answers.shift());
    expect(askOpeningItc(translate, 'B1')).toEqual({ cgst: 1.01, sgst: 1, igst: 0 });
  });

  it('gives nothing when cancelled or not a number of 0 or more', () => {
    spyOn(window, 'prompt').and.returnValues(null);
    expect(askOpeningItc(translate, 'B1')).toBeNull();
    (window.prompt as jasmine.Spy).and.returnValues('-2');
    expect(askOpeningItc(translate, 'B1')).toBeNull();
  });
});
