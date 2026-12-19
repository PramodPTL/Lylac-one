package com.salesmanager.test.shop.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.salesmanager.shop.store.api.PageSize;

class PageSizeTest {

  @Test
  void aRequestCannotAskForMoreThanTheMaximum() {
    assertEquals(PageSize.MAX, PageSize.cap(Integer.MAX_VALUE));
    assertEquals(100, PageSize.cap(100));
  }
}
