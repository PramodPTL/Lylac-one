import { describe, expect, it } from "vitest";
import { checkRequiredEnv, findEnvProblems } from "./requiredEnv";

const good = { NEXT_PUBLIC_API_URL: "https://api.example.in", NEXT_PUBLIC_STORE_CODE: "DEFAULT" };

describe("findEnvProblems", () => {
  it("accepts a complete configuration", () => {
    expect(findEnvProblems(good)).toEqual([]);
  });

  it("names each missing setting", () => {
    const problems = findEnvProblems({});
    expect(problems).toHaveLength(2);
    expect(problems[0]).toContain("NEXT_PUBLIC_API_URL is not set");
    expect(problems[1]).toContain("NEXT_PUBLIC_STORE_CODE is not set");
  });

  it("rejects a URL that is not http(s) or ends with a slash", () => {
    expect(findEnvProblems({ ...good, NEXT_PUBLIC_API_URL: "ftp://x" })[0]).toContain("http or https");
    expect(findEnvProblems({ ...good, NEXT_PUBLIC_API_URL: "https://api.example.in/" })[0]).toContain('end with "/"');
  });
});

describe("checkRequiredEnv", () => {
  it("throws with every problem listed", () => {
    expect(() => checkRequiredEnv({ NEXT_PUBLIC_STORE_CODE: "DEFAULT" })).toThrow(/NEXT_PUBLIC_API_URL is not set/);
  });
});
