import { describe, expect, it } from "vitest";
import { homeQuestions } from "./homeSections";

describe("the home page questions", () => {
  it("are five, each with an answer from the help centre", () => {
    const questions = homeQuestions();
    expect(questions).toHaveLength(5);
    for (const { question, answer } of questions) expect(answer.join(" ").length, question).toBeGreaterThan(40);
  });
});
