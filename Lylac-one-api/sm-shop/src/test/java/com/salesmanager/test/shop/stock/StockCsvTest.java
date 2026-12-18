package com.salesmanager.test.shop.stock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.services.catalog.product.stock.StockCount;
import com.salesmanager.shop.store.controller.stock.StockCsv;

/** Reading a stock CSV (ADR 0022, plan module 8.13). */
class StockCsvTest {

  @Test
  void readsSkuAndQuantityWithOrWithoutAHeader() {
    List<StockCount> withHeader = StockCsv.read("sku,quantity\nPARA-500,12\r\nCROCIN,0\n\n");
    assertEquals(List.of(new StockCount("PARA-500", 12), new StockCount("CROCIN", 0)), withHeader);

    List<StockCount> without = StockCsv.read("PARA-500,12");
    assertEquals(List.of(new StockCount("PARA-500", 12)), without);
  }

  @Test
  void followsTheHeadersColumnOrderAndQuotes() {
    List<StockCount> counts = StockCsv.read("\uFEFFName,Qty,SKU\n\"Paracetamol, 500 mg\",7,\"PARA-500\"\n");
    assertEquals(List.of(new StockCount("PARA-500", 7)), counts);
  }

  @Test
  void keepsALineWithAQuantityThatIsNotAWholeNumberSoTheImportReportsIt() {
    List<StockCount> counts = StockCsv.read("sku,quantity\nPARA-500,twelve\nCROCIN,2.5\nDOLO,-1\nAVIL");
    assertEquals(4, counts.size());
    assertNull(counts.get(0).quantity());
    assertNull(counts.get(1).quantity());
    assertEquals(-1, counts.get(2).quantity());
    assertNull(counts.get(3).quantity());
    assertTrue(StockCsv.read("").isEmpty());
  }
}
