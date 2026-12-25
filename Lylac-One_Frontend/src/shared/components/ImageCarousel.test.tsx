import { act, cleanup, fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ImageCarousel, type CarouselSlide } from "./ImageCarousel";

const slides: CarouselSlide[] = ["Monsoon care", "Vitamins", "Baby care"].map((name) => ({
  key: name,
  name,
  content: <p>{name}</p>,
}));

function reducedMotion(on: boolean) {
  vi.stubGlobal("matchMedia", (query: string) => ({
    matches: on && query.includes("reduce"),
    addEventListener: () => {},
    removeEventListener: () => {},
  }));
}

const current = () => screen.getAllByRole("button", { name: /^Slide/ }).findIndex((dot) => dot.getAttribute("aria-current") === "true");

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

// Storefront plan §8.4: the banner carousel moves by keyboard, names its slides, plays every six
// seconds and never plays with reduced motion.
describe("ImageCarousel", () => {
  it("moves with the arrow keys and announces the slide the customer chose", () => {
    reducedMotion(false);
    render(<ImageCarousel label="Offers" slides={slides} />);
    const carousel = screen.getByRole("region", { name: "Offers" });
    fireEvent.keyDown(carousel, { key: "ArrowRight" });
    expect(current()).toBe(1);
    expect(screen.getByText("Slide 2 of 3: Vitamins", { selector: "p" })).toBeTruthy();
    fireEvent.keyDown(carousel, { key: "ArrowLeft" });
    fireEvent.keyDown(carousel, { key: "ArrowLeft" });
    expect(current()).toBe(2);
  });

  it("lets the keyboard reach the slides' track and move it from there", () => {
    reducedMotion(false);
    const { container } = render(<ImageCarousel label="Offers" slides={slides} />);
    const track = container.querySelector(".snap-x") as HTMLElement;
    expect(track.tabIndex).toBe(0);
    track.focus();
    fireEvent.keyDown(track, { key: "ArrowRight" });
    expect(current()).toBe(1);
  });

  it("plays every six seconds, and not at all with reduced motion", () => {
    vi.useFakeTimers();
    reducedMotion(false);
    const { unmount } = render(<ImageCarousel label="Offers" slides={slides} />);
    act(() => vi.advanceTimersByTime(6000));
    expect(current()).toBe(1);
    unmount();

    reducedMotion(true);
    render(<ImageCarousel label="Offers" slides={slides} />);
    act(() => vi.advanceTimersByTime(18000));
    expect(current()).toBe(0);
    expect(screen.getByRole("button", { name: "Play slides" })).toBeTruthy();
  });

  it("shows no controls for one slide", () => {
    reducedMotion(false);
    render(<ImageCarousel label="Offers" slides={slides.slice(0, 1)} />);
    expect(screen.queryByRole("button")).toBeNull();
  });
});
