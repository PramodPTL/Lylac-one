import { parseCsv, readSheet, SheetError, toCsv } from './spreadsheet';

/**
 * A workbook made with openpyxl: a hidden sheet, then "Stock" with a barcode, 5% and dates as numbers, a yes/no cell,
 * an empty row, and a cell written in two styles.
 */
const WORKBOOK = ''
  + 'UEsDBBQAAAAIADiSIl5Gx01IlwAAAM0AAAAQAAAAZG9jUHJvcHMvYXBwLnhtbE2PTQvCMBBE/0ro3aS16EFiQdSj6Ml7TDc2kGSXZIX476WCH7'
  + 'cZhvdg9CUjQWYPRdQYUtk2EzNtlCp2gmiKRIJUY3CYo+EiMd8VOuctHNA+IiRWy7ZdK6gMaYRxQV9hM+gdUfDWsMc0nLzNWNCxOFYLQewxkmF/'
  + 'CyCUOBMketYgetnJlVb/4Gy5Qi5z7mX3Hj9dq9+B4QVQSwMEFAAAAAgAOJIiXsFgwtDvAAAAKwIAABEAAABkb2NQcm9wcy9jb3JlLnhtbM2SwU'
  + 'oDMRCGX6XkvjtJWqyE7V4UTy0IFhRvIZm2wc0mJCO7fXvZ2G4RfQCvMz/f/w1MY6IyIeFzChETOcyL0Xd9ViZu2IkoKoBsTuh1rkPEfvTdISSv'
  + 'KdchHSFq86GPCJLzO/BI2mrSMAGrOBNZ21ijTEJNIV3w1sz4+Jm6ArMGsEOPPWUQtQDWTo3xPHYN3AATjDD5/D1AOxPL9E9s2QC7JMfs5tQwDP'
  + 'WwLDnJuYC33falnFu5PpPuDbLFmJ2ic8QNuza/Lh8e90+slVyuKy4qLvdCqtVare7fJ9cffjdhH6w7uH9sfBVsG/j1F+0XUEsDBBQAAAAIADiS'
  + 'Il6ZXJwjDwYAAJwnAAATAAAAeGwvdGhlbWUvdGhlbWUxLnhtbO1aXXObOBR9z6/QaGf2bWsw4NhpSCf+anebtJnE250+XmMZ1AiJEXIS//sdge'
  + '0gwNjtOpt0N34IQdI5956rK12EffruIWbojsiUCu5j+42F350dncKJikhM0EPMeHoCPo6USk5arTSISAzpG5EQ/hCzuZAxqPSNkGFrJuGe8jBm'
  + 'rbZldVoxUI4Rh5j4+PN8TgOCJpoSnx0htOYfMRITrlLdlrUGTN4EmeUiEuf92YjZrb2+y+7TZTpgEt0B8/E95TNxPyEPCiMGqRow6WMr++DWhq'
  + 'NlkJzCCVO7KAt04+xj0hUIMg/bJp0Mpxs+e+z2jodlb9qGNw3w0Wg0GNll60U4BAHhZUFFCnfctfslD0qgDU2DJwPLs9xamqo3znaaXr/f93p1'
  + 'NE6Fxt1O07U67nm7jsat0HgNsemfDwadOhqvQtPZTjM+7nXcWppOgSZilN9uJ9FZW040A3IKJ3PBPjSzdC3L6pay30Tpls2y2yzEueBqx0qM4Z'
  + 'uQY8GVYZ2BohypZULmEBAfDyCeSgqPHmSjCBSGlPqCdHufdgulgaSJ8vEfCXBcGPvrLw/jcXv4Nrs6zluU/2PpBsfqu6vrcX4dOPn1fPy2ycgH'
  + '4GHJSL83tDV2cOxamZHzwSgz0vdsbxdZWiLz+t2+xrpjz9mFVSVsx+tndo+HuchOxxrpa+986DZynUuYFrkmNCYp+kTu0bWIgTe6QabyB6GTCK'
  + 'gBhUjE5cwwECMVGYhPS2CNgD4xZ+uLpHzWiHi/+GbouYnkQtEmxMcoNhCXQrC+kM3aP2o3itoXPNzhl1wUAdcAd41uDUq5NVokEYkrK8/ERMSQ'
  + 'csWAKwgJJwrpPnFLSBP+K6XG/FzSQIpUzBX6SlEfaHMgJ3Sq6tEfaAwMlo2+TyIwInr5BfUFazQ4JHcmBHgIrNEIYcYsvIeFgrhZFcSsCLkAFT'
  + 'UKuVnKwJi4VEngIWECjWYkTRvBn+XSkPQRGN2RWZdsGZsQqehtI+QChChChuJ2EEGcNOuiPCqCfk9vhWCAroRq9k+Ya1jfC0aB786oL5SoH9yc'
  + '/qRhVJ+MumchzRJaqX26HlK+Vz1kdCrLKl7r4Yuqh+eSNu8L5Sq4E/AfrX1DWPArwqPX0vda+l5L30sqfTt3pO8seGZxy4+R6yPi46kx3nVonF'
  + 'PGbtSSkYvUrJOpYHQ2pow9tubtGd/mPJtEAyYNWa1a7CmchBKyRiSF+ouq6CaChPjYxiULYWr4smlFiUh9bGGza7tT5XH5ay7KVT7IM19DmXyg'
  + 'LsUsH+dY9QMzoWu7JXdb2t+tEhxt+lAynOPnkmHnjAfSYXt76tgyb9+lI28ppZl+OKQcAQ99bHfauTqUBsDITKdpKcnX6fzycjyNYEZWSW7vF1'
  + 'XbOXR2dP95chR09Jzn0nGILC8KcfcVUr8enjrNrV1pnlWamqKhaXltJWEc3fu457U9jAJIfDxnoDAK4mTm41QXWGAh93GgZHmZ1Bah/YNfCv2W'
  + 'iJYCb9UN2xr2LeUuo01kqoaQRjlxNqocXcZrQtX2XD0lTxur1lOrcLr2z6oiv6vJcDKfk0DVZnmhq2Q676nb78VCEXkTze7RlC3kNcx87ObLcU'
  + 'ZT5eP2+kb62HNXK9WsLPU7U/l7i5oNLP/mhCURrOpqd/t+k9NVV8TG//Is1Eh+bC7F6Kli5/yLsWvYq19j97yxW+0dhBNnVglEADGRgPTm4GMh'
  + 'VSRCCUlEg7EUXNVJlEIhBkoHADH9Db2ODLkrFc61Pzl/xSyjYaSuaYgkDX2sIknIlVrF+/us2u3ax/psA1sZqeyQ1VjoCCU14ZmSO8ImejPv6G'
  + 'nCKFoXp+q+a+C3JGyp2dxbp+H4f3sWdfc9ix7i8GNIcA95hnObznCFB7Hec6k98MN8e89pa3tP+DCfgIqQ/uPjgMqAEVyRr5/XJ+KaBAptXnwg'
  + '5ePfuqutfdM49bHdrarStrWJn+UE/JiSNWJqp+hlvh4p5NqWg2011w4h5AlyzatJtZr1vV+m6ba6epEdTuPCW1DdUPllm34Cmn4jgRqSOSyYSl'
  + 'urVvKgJAzWv725SFXr7GjDcHb0N1BLAwQUAAAACAA4kiJeAU3qfjgBAAALAgAAGAAAAHhsL3dvcmtzaGVldHMvc2hlZXQxLnhtbE1R0U7DMAz8'
  + 'lSgfsHRIAzSlkcYQggekahPwnLVuGy2Ji+PR8fco3VbxdmfZ5ztbj0jH1AOwOAcfUyl75mGtVKp7CDYtcIB4Dr5FCpbTAqlTaSCwzTQUvLorin'
  + 'sVrIvS6KlWkdF4Yu8iVCTSKQRLv0/gcSzlUt4KO9f1nAvK6MF2sAf+GCpSRqtZpXEBYnIYBUFbys1yvZn6p4ZPB2P6h0VOckA8ZvLWlLLIhsBD'
  + 'zVnB1ux+YAveZyEp0vdVU84r8+B/fFN/mbJXJA42wRb9l2u4L+WjFA209uR5h+MrXPOsZoPPlq3RhKOgnNPoOoO8m0vpYr7Pnkka7ZLRbCJqxU'
  + 'arzFRttCKc3Vyk8pneLXUuJuGh5VIWi4eVFHRZfSGMw3TmAzJjmGAPtgHKDSspWkS+kZx8/r/5A1BLAwQUAAAACAA4kiJedaEPdTUCAABNBQAA'
  + 'GAAAAHhsL3dvcmtzaGVldHMvc2hlZXQyLnhtbH1Uy5LaMBC85ytUSoUjMgYDC7KqsrBLcsgWBXmchT1g18qWIw2P/fuUBOsAsXPyaKa7pWlrxI'
  + '/avNoMAMmpUKWNaYZYTRizSQaFtF1dQXkq1FabQqLtarNjtjIgU08qFAuDYMgKmZdUcJ9bGsH1HlVewtIQuy8Kad4eQeljTHv0PbHKdxm6BBO8'
  + 'kjtYA/6oloYJzmqVNC+gtLkuiYFtTD/3JovI4T3gZw5HexUT18lG61e3+JrGNHAHAgUJOgWZYH6AGSjlhCixvy+atN7SEa/jd/Vn3/vSkI20MN'
  + 'PqV55iFtMxJSls5V7hSh+/wKWfvwecS5SCG30kxvUpeOICtzfGNC+dP2s0VPDcCo5iaXS6T5C8yAI4Q8GZy7Pkwnts4z1KQ2Y6beLM2jiL9Xfy'
  + 'qYEwbyM8narcvDUwntoYq1MD+vlfdF1btCm9aLxrjhl9rJ0Na2fDFoG5Vpp0ZFFNCR1GASUdhdNTZ4fTJp/PKu42H8T4IeiF/UE0HI0fAs4O19'
  + '6GlFh/oWt00A2iW9D8DLqWHAwHo9Et6ulc3/h677a2aGtKftj8x5SoNiVq5BvB/cBPbCUTiGllwII5ABWrPMnIWdl4nHGTuCEHqS7TynwGBcIJ'
  + 'a+DdxYtubAkf7myJvC39G1vGvbA76I/uHFw0nx9F52PYH4RT94lG/jMcTpscYVfD6B6ab9Ls8tISBVuMadAdRZSY8/CeF6gr/183GlEXPsxApm'
  + 'AcIKJkqzW+L5wd9Qsq/gBQSwMEFAAAAAgAOJIiXrz3zf+cAgAAtQsAAA0AAAB4bC9zdHlsZXMueG1s3Vbfa9swEP5XjN5bJXFromL7YYbCYBuF'
  + '9mGvTiTHAv3wLLnE++vHWa6TtLpCx/oym6DTffq+O+lOOLnzoxKPrRA+OWplXEFa77s7St2+Fbp217YT5qhVY3tde3dt+wN1XS9q7oCkFd2sVh'
  + 'nVtTSkzM2g77V3yd4OxhckXVxJGL7ygqyzG5IEucpyUZBxHMcrra84JzS6/vZyPedUawosZH2G6SftndZ3zgGPzrmWeWPNKeU1CY4yN7UWyXOt'
  + 'ClLVSu56Caym1lKNwb0Bx94q2ye+FVoAmZa5+x3gdZjBMc46WhrbT7FDhGmABKRSSwIbEhxl3tXei97cS6UmzuR8AyWz/TR2oiCHvh7Xm1tyIk'
  + 'yDK/Od7bnoL/YZXGWuRONpmffy0MLobUcB9N5qWuZc1gdr6imHF8ZsuDLfC6UeoYd+Nhfax+asJCsoiFlMqdRsBpkwAf1ztaB9JnvzV7JJJ5+t'
  + '/zJ4b800/zVYLx560cjjND82S/wLdfap6nNXf6J+9q/16VyPs6JflHzxJnB1CvID7qA6SSS7QSovzTxrJefCvKm8K3Nf75S41F+RhIumHpR/Ws'
  + 'CCnOzvgstBs2XVA2xrXnWyv0GHr7Pl3royl4aLo+DVPO0Pu8lM+sOuIKv5AcJr5H564gjGCVgcAQyLg2WAcQILi/M/7WeL7idgWG7bKLJFOVuU'
  + 'E1gxpJpeLE6cwxhj8Z0ylqZZhp1oVUUzqLBzyzL4xdWw3ICBxYFIHztrvNp4h7zfB1hN3+sQbKd4J2I7xc8akPi5AYOxeLWxOMDAqoD1DsSPx4'
  + 'GeinPSFKqK5YbdYBxhDEOgF+M9mmXI6WTwxuuD3ZI0ZSyOABbPIE0xBG4jjmAZQA4YkqbTd/DV94i+fKfo6Y96+QdQSwMEFAAAAAgAOJIiXpeK'
  + 'uxzAAAAAEwIAAAsAAABfcmVscy8ucmVsc53SS2oDMQyA4asM3neUptBFyGTVTXal5AKqrXkwtiVklbq3D8kmmdAX2YufT0LbN4poE+cyTlKamm'
  + 'IunRvNZANQ/EgJS8tCuabYsya00rIOIOhnHAjWq9Uz6HXD7bbXzebwJfSfIvf95OmF/UeibN+EbyZcc0AdyDpXI3yyzu/Mc1tTdM0+dE734dHB'
  + 'nZaft4NEhgENwbPSgygLqU1ULpzA/lVZynliAVrfDfr7OFSNcqDwOwlFFqKnkwgWP7A7AlBLAwQUAAAACAA4kiJevMos5VABAACtAgAADwAAAH'
  + 'hsL3dvcmtib29rLnhtbLWS3U7DMAyFX6XKA5BuAiSmtjcgfiQEE0Pcu4lLrSVxlXhs7OlRMzomccMNV4l9LOucL6m2HNct87rYeRdSrXqRYaF1'
  + 'Mj16SGc8YNh513H0IOmM47tOQ0SwqUcU7/S8LC+1BwqqqaZdy6hPCxY0Qhx0U42NN8Jt+tHHsvigRC05ks9a5btDVXgK5GmPtlalKlLP23uOtO'
  + 'cg4FYmsnO1mh2EN4xC5ld7NZp8hTbljkD7AkJcq8uyVEVHMUmeyPvBCH3gK7R5FjbCt+QE4w0I3kXeDBTeR0k3lT6JkTlM5wHiIv4FI3cdGbxh'
  + 's/EY5MAxohsNhtTTkFQRwGOt7slaDGMgRHmwh3ACgrXqv6W4IFur+GCzvf+zshI26xMn86OT46MdrcwzqQmPxY4C2ifwmHRTGXBmGYvxyInm5x'
  + 'ezK1V0G+euwZnn8MhgJ9rTT2m+AFBLAwQUAAAACAA4kiJejfcsWrQAAACJAgAAGgAAAHhsL19yZWxzL3dvcmtib29rLnhtbC5yZWxzxZIxDoMw'
  + 'DEWvgnIADLTqUEGnLqwVF4jAEERCothV4fZVYYBIHbqgTtb38P6T7PyBWnJvR1K9o2gyeqRCKGZ3BaBaoZEUW4fjZHRrvZFMsfUdOFkPskPIku'
  + 'QCfs8Qt3zPjKrZ4S9E27Z9jXdbPw2O/AUML+sHUogsokr6DrkQMOltTbCMNJ6MFlHZFMKXTSrg30JZIJQdKEQ8a6TNZs1B/enAelZocGtf4roM'
  + 'b3L+OEDwebc3UEsDBBQAAAAIADiSIl5upyS8HgEAAFcEAAATAAAAW0NvbnRlbnRfVHlwZXNdLnhtbMWUv04DMQzGX+WUtWpSOjCgXhdghQ68QE'
  + 'h8vahJHNluub49uusfCVROVEViiYfY38/2F2Xxti/AVZdi5lq1IuXBGHYtJMsaC+QuxQYpWWGNtDbFuo1dg5nPZvfGYRbIMpVeQy0XT9DYbZTq'
  + 'uRPIHDDXiiCyqh4PiT2rVraUGJyVgNnssv9GmR4JmiAOOdyGwpMuRWUuEvqbnwHHutcdEAUP1cqSvNgEtTJdNCz7CKzHJS70iE0THHh02wRZNB'
  + 'cC67kFkBT1QXQyTpYWEhzOu5v5g8wY0KNbERY2Dgmux50s6aunhbAASRgf8Uy0pdw8H/Rue/C/ZHfRfCBtBj/YDOH2HX/1+Kx/ZR/zf+zjHXHz'
  + '10+9jzrZkE98M/wny09QSwECFAMUAAAACAA4kiJeRsdNSJcAAADNAAAAEAAAAAAAAAAAAAAAgAEAAAAAZG9jUHJvcHMvYXBwLnhtbFBLAQIUAx'
  + 'QAAAAIADiSIl7BYMLQ7wAAACsCAAARAAAAAAAAAAAAAACAAcUAAABkb2NQcm9wcy9jb3JlLnhtbFBLAQIUAxQAAAAIADiSIl6ZXJwjDwYAAJwn'
  + 'AAATAAAAAAAAAAAAAACAAeMBAAB4bC90aGVtZS90aGVtZTEueG1sUEsBAhQDFAAAAAgAOJIiXgFN6n44AQAACwIAABgAAAAAAAAAAAAAAICBIw'
  + 'gAAHhsL3dvcmtzaGVldHMvc2hlZXQxLnhtbFBLAQIUAxQAAAAIADiSIl51oQ91NQIAAE0FAAAYAAAAAAAAAAAAAACAgZEJAAB4bC93b3Jrc2hl'
  + 'ZXRzL3NoZWV0Mi54bWxQSwECFAMUAAAACAA4kiJevPfN/5wCAAC1CwAADQAAAAAAAAAAAAAAgAH8CwAAeGwvc3R5bGVzLnhtbFBLAQIUAxQAAA'
  + 'AIADiSIl6XirscwAAAABMCAAALAAAAAAAAAAAAAACAAcMOAABfcmVscy8ucmVsc1BLAQIUAxQAAAAIADiSIl68yizlUAEAAK0CAAAPAAAAAAAA'
  + 'AAAAAACAAawPAAB4bC93b3JrYm9vay54bWxQSwECFAMUAAAACAA4kiJejfcsWrQAAACJAgAAGgAAAAAAAAAAAAAAgAEpEQAAeGwvX3JlbHMvd2'
  + '9ya2Jvb2sueG1sLnJlbHNQSwECFAMUAAAACAA4kiJebqckvB4BAABXBAAAEwAAAAAAAAAAAAAAgAEVEgAAW0NvbnRlbnRfVHlwZXNdLnhtbFBL'
  + 'BQYAAAAACgAKAIQCAABkEwAAAAA=';

const bytes = (base64: string) => Uint8Array.from(atob(base64), c => c.charCodeAt(0));

describe('spreadsheet files', () => {
  it('reads quoted cells with commas, quotes and line breaks', () => {
    expect(parseCsv('\uFEFFa,b\r\n"x, ""y""\nz",2\r\n\r\n,\r\n')).toEqual([['a', 'b'], ['x, "y"\nz', '2']]);
  });

  it('writes what it can read again', () => {
    const rows = [['a', 'b'], ['x, "y"\nz', '']];
    expect(parseCsv(toCsv(rows))).toEqual(rows);
  });

  it('reads the first visible sheet of an Excel file as somebody would type it', async () => {
    expect(await readSheet(new Blob([bytes(WORKBOOK)]))).toEqual([
      ['Product Name', 'Bar Code', 'GST %', 'Expiry', 'Rx', '', 'Note'],
      ['Dolo & "650" <x>', '8901234567890', '5', '2027-03-31', 'yes', '', 'a\nb'],
      ['Rich text', '', '0.29', '2028-02-29', '', '', 'दवा'],
    ]);
  });

  it('reads a CSV that Excel saved in the Windows code page', async () => {
    const bytesOfFile = new Uint8Array([0x6e, 0x0a, 0x93, 0x78, 0x94]);
    expect(await readSheet(new Blob([bytesOfFile]))).toEqual([['n'], ['\u201cx\u201d']]);
  });

  it('says why a file cannot be read', async () => {
    const problem = (b: number[]) =>
      readSheet(new Blob([new Uint8Array(b)])).then(() => 'none', (e: SheetError) => e.code);
    expect(await problem([0xd0, 0xcf, 0x11, 0xe0, 1, 2])).toBe('OLD_EXCEL');
    expect(await problem([0x50, 0x4b, 0x03, 0x04, 1, 2, 3])).toBe('UNREADABLE');
  });
});
