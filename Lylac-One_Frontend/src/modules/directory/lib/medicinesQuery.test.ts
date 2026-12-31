import { describe, expect, it } from "vitest";
import { medicinesHref, parseMedicinesQuery } from "./medicinesQuery";

describe("the address of the medicines page", () => {
  it("reads back what it wrote", () => {
    const query = { q: "vitamin c", sort: "newest" as const, page: 3 };
    expect(medicinesHref(query)).toBe("/medicines?q=vitamin+c&sort=newest&page=3");
    expect(parseMedicinesQuery({ q: "vitamin c", sort: "newest", page: "3" })).toEqual(query);
    expect(medicinesHref(parseMedicinesQuery({}))).toBe("/medicines");
  });

  it("ignores values it does not know", () => {
    expect(parseMedicinesQuery({ q: ["a", "b"], sort: "price", page: "-2" })).toEqual({ q: "a", sort: "name", page: 1 });
    expect(parseMedicinesQuery({ q: "x".repeat(300) }).q).toHaveLength(100);
  });
});
