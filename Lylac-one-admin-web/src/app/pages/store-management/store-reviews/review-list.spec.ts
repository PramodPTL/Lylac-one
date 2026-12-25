import { reasonProblem, replyProblem, reviewSource, starsLabel, statusKey } from './review-list';

describe('reviews screen helpers', () => {
  it('shows stars as text', () => {
    expect(starsLabel(4)).toBe('★★★★☆');
    expect(starsLabel(0)).toBe('☆☆☆☆☆');
    expect(starsLabel(9)).toBe('★★★★★');
  });

  it('names the status', () => {
    expect(statusKey('REPORTED')).toBe('REVIEWS.STATUS_REPORTED');
  });

  it('checks a reply', () => {
    expect(replyProblem('  ')).toBe('REVIEWS.REPLY_EMPTY');
    expect(replyProblem('a'.repeat(1001))).toBe('REVIEWS.REPLY_TOO_LONG');
    expect(replyProblem('Thank you for the kind words.')).toBeNull();
  });

  it('checks a reason', () => {
    expect(reasonProblem('')).toBe('REVIEWS.REASON_EMPTY');
    expect(reasonProblem('a'.repeat(301))).toBe('REVIEWS.REASON_TOO_LONG');
    expect(reasonProblem('Names a member of staff')).toBeNull();
  });

  it('says who and what a review is about, never contact details', () => {
    expect(reviewSource({ id: 1, kind: 'store', rating: 5, firstName: 'Asha', orderId: 5012, status: 'PUBLISHED' }))
      .toBe('Asha, #5012');
    expect(reviewSource({ id: 2, kind: 'product', rating: 3, firstName: null, orderId: 7, productName: 'ORS sachets',
      status: 'HIDDEN' })).toBe('-, #7, ORS sachets');
  });
});
