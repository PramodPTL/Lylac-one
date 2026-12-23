package com.salesmanager.test.shop.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.salesmanager.shop.store.api.PageSize;
import com.salesmanager.shop.store.controller.search.facade.SearchFacadeImpl;

/** POST /api/v1/search answers between 1 and PageSize.MAX products (release 0). */
class SearchPageSizeTest {

  @Test
  void aSearchCannotAskForMoreThanTheMaximum() {
    assertEquals(PageSize.MAX, SearchFacadeImpl.pageSize(Integer.MAX_VALUE));
    assertEquals(100, SearchFacadeImpl.pageSize(100));
  }

  @Test
  void zeroOrLessNoLongerMeansEveryMatch() {
    assertEquals(1, SearchFacadeImpl.pageSize(0));
    assertEquals(1, SearchFacadeImpl.pageSize(-5));
  }
}
