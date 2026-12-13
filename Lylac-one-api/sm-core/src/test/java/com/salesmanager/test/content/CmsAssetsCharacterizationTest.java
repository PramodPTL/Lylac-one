package com.salesmanager.test.content;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.inject.Inject;
import jakarta.inject.Named;

import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.Test;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.cms.content.ContentAssetsManager;
import com.salesmanager.core.business.modules.cms.content.infinispan.CmsStaticContentFileManagerImpl;
import com.salesmanager.core.business.modules.cms.product.ProductAssetsManager;
import com.salesmanager.core.business.services.content.ContentService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.file.ProductImageSize;
import com.salesmanager.core.model.catalog.product.image.ProductImage;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.ImageContentFile;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.content.OutputContentFile;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.test.common.AbstractSalesManagerCoreTestCase;

/**
 * Characterization of the default (Infinispan) CMS: ProductAssetsManager and ContentAssetsManager.
 *
 * Written against the Infinispan 9.4 tree implementation before the Infinispan 16 port (B3c), so
 * the port can show it keeps the same results, including the quirks of the original code (for
 * example the remove methods that do not remove anything). Covers the flows of the ignored
 * ContentImagesTest and StaticContentTest without machine-specific paths.
 *
 * Every run uses fresh store codes, because the store is persistent on disk.
 */
public class CmsAssetsCharacterizationTest extends AbstractSalesManagerCoreTestCase {

	@Inject
	@Named("defaultProductAssetsManager")
	private ProductAssetsManager productAssets;

	@Inject
	@Named("defaultContentAssetsManager")
	private ContentAssetsManager contentAssets;

	@Inject
	@Named("defaultDownloadsManager")
	private ContentAssetsManager downloadsAssets;

	@Inject
	private ContentService contentService;

	private static final Optional<String> NO_PATH = Optional.empty();

	private static String uniqueCode(String prefix) {
		return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
	}

	private static byte[] bytes(String s) {
		return s.getBytes(StandardCharsets.UTF_8);
	}

	private static Product product(String storeCode, String sku) {
		MerchantStore store = new MerchantStore();
		store.setCode(storeCode);
		Product p = new Product();
		p.setSku(sku);
		p.setMerchantStore(store);
		return p;
	}

	private static ProductImage productImage(Product product, String name) {
		ProductImage pi = new ProductImage();
		pi.setProduct(product);
		pi.setProductImage(name);
		return pi;
	}

	private static ImageContentFile imageFile(String name, FileContentType type, byte[] content) {
		ImageContentFile f = new ImageContentFile();
		f.setFileName(name);
		f.setFileContentType(type);
		f.setFile(new ByteArrayInputStream(content));
		return f;
	}

	private static InputContentFile inputFile(String name, FileContentType type, byte[] content) {
		InputContentFile f = new InputContentFile();
		f.setFileName(name);
		f.setFileContentType(type);
		f.setFile(new ByteArrayInputStream(content));
		return f;
	}

	private static Set<String> names(List<OutputContentFile> files) {
		return files.stream().map(OutputContentFile::getFileName).collect(Collectors.toSet());
	}

	@Test
	public void wiring() {
		// defaultContentAssetsManager and defaultDownloadsManager are the same singleton
		// (factory-method getInstance), so both beans share one cache manager.
		assertSame(contentAssets, downloadsAssets);
		// Which of the two cache managers ends up set depends on the bean initialization order
		// (sm-core tests: FilesRepository / "store-merchant"; the sm-shop data in files/ shows
		// DownlaodRepository / "product-file"). The root name always follows the cache manager.
		CmsStaticContentFileManagerImpl impl = (CmsStaticContentFileManagerImpl) contentAssets;
		assertEquals(impl.getCacheManager().getRootName(), impl.getRootName());
		assertTrue(Arrays.asList("store-merchant", "product-file").contains(impl.getRootName()));
		assertNull(contentAssets.getCmsManager());
	}

	@Test
	public void productImages() throws Exception {
		String store = uniqueCode("PIMG");
		String otherStore = store + "X"; // same prefix, different store
		Product product = product(store, "SKU-1");
		ProductImage image = productImage(product, "a.png");

		productAssets.addProductImage(image, imageFile("a.png", FileContentType.PRODUCT, bytes("small-1")));
		productAssets.addProductImage(image, imageFile("a.png", FileContentType.PRODUCTLG, bytes("large-1")));

		OutputContentFile small = productAssets.getProductImage(store, "SKU-1", "a.png");
		assertArrayEquals(bytes("small-1"), small.getFile().toByteArray());
		assertEquals("image/png", small.getMimeType());
		assertEquals("a.png", small.getFileName());

		assertArrayEquals(bytes("small-1"),
				productAssets.getProductImage(store, "SKU-1", "a.png", ProductImageSize.SMALL).getFile().toByteArray());
		assertArrayEquals(bytes("large-1"),
				productAssets.getProductImage(store, "SKU-1", "a.png", ProductImageSize.LARGE).getFile().toByteArray());
		assertArrayEquals(bytes("small-1"), productAssets.getProductImage(image).getFile().toByteArray());

		// overwrite
		productAssets.addProductImage(image, imageFile("a.png", FileContentType.PRODUCT, bytes("small-2")));
		assertArrayEquals(bytes("small-2"), productAssets.getProductImage(store, "SKU-1", "a.png").getFile().toByteArray());

		// missing image, other sku, other store
		assertNull(productAssets.getProductImage(store, "SKU-1", "missing.png"));
		assertNull(productAssets.getProductImage(store, "SKU-2", "a.png"));
		assertNull(productAssets.getProductImage(otherStore, "SKU-1", "a.png"));
		assertNull(productAssets.getProductImage(otherStore, "SKU-1", "a.png", ProductImageSize.LARGE));

		// listings: images are stored two levels below the merchant node, so both are empty
		assertTrue(productAssets.getImages(product).isEmpty());
		assertTrue(productAssets.getImages(store, FileContentType.PRODUCT).isEmpty());
		assertTrue(productAssets.getImages(otherStore, FileContentType.PRODUCT).isEmpty());

		// the remove methods address the wrong node or key and leave the images in place
		productAssets.removeProductImage(image);
		productAssets.removeProductImages(product);
		productAssets.removeImages(store);
		assertArrayEquals(bytes("small-2"), productAssets.getProductImage(store, "SKU-1", "a.png").getFile().toByteArray());
		assertArrayEquals(bytes("large-1"),
				productAssets.getProductImage(store, "SKU-1", "a.png", ProductImageSize.LARGE).getFile().toByteArray());
	}

	@Test
	public void productImageWithOtherContentTypeGoesToTheSkuNode() throws Exception {
		String store = uniqueCode("PIMO");
		Product product = product(store, "SKU-9");

		// any type other than PRODUCT / PRODUCTLG: node path "<store>/<sku>/" = the sku node
		productAssets.addProductImage(productImage(product, "b.jpg"), imageFile("b.jpg", FileContentType.IMAGE, bytes("other")));

		assertNull(productAssets.getProductImage(store, "SKU-9", "b.jpg"));
		assertNull(productAssets.getProductImage(store, "SKU-9", "b.jpg", ProductImageSize.LARGE));
		assertTrue(productAssets.getImages(product).isEmpty());
		// the store listing now finds a key on the sku node, but reads it from the merchant node
		try {
			productAssets.getImages(store, FileContentType.PRODUCT);
			fail("expected ServiceException");
		} catch (ServiceException expected) {
			// NullPointerException on the missing bytes, wrapped
		}
	}

	@Test
	public void contentFiles() throws Exception {
		String store = uniqueCode("CNT");
		String otherStore = store + "X";

		contentAssets.addFile(store, NO_PATH, inputFile("x.jpg", FileContentType.IMAGE, bytes("img-x")));
		contentAssets.addFiles(store, NO_PATH, Arrays.asList(
				inputFile("y.jpg", FileContentType.IMAGE, bytes("img-y")),
				inputFile("s.css", FileContentType.STATIC_FILE, bytes("css-s"))));

		OutputContentFile x = contentAssets.getFile(store, NO_PATH, FileContentType.IMAGE, "x.jpg");
		assertArrayEquals(bytes("img-x"), x.getFile().toByteArray());
		assertEquals("image/jpeg", x.getMimeType());
		assertEquals("x.jpg", x.getFileName());
		assertEquals(FileContentType.IMAGE, x.getFileContentType());

		// the type is part of the path
		assertNull(contentAssets.getFile(store, NO_PATH, FileContentType.LOGO, "x.jpg"));
		assertNull(contentAssets.getFile(store, NO_PATH, FileContentType.IMAGE, "missing.jpg"));

		assertEquals(new HashSet<>(Arrays.asList("x.jpg", "y.jpg")),
				new HashSet<>(contentAssets.getFileNames(store, NO_PATH, FileContentType.IMAGE)));
		assertEquals(new HashSet<>(Arrays.asList("s.css")),
				new HashSet<>(contentAssets.getFileNames(store, NO_PATH, FileContentType.STATIC_FILE)));
		assertTrue(contentAssets.getFileNames(store, NO_PATH, FileContentType.LOGO).isEmpty());

		List<OutputContentFile> images = contentAssets.getFiles(store, NO_PATH, FileContentType.IMAGE);
		assertEquals(new HashSet<>(Arrays.asList("x.jpg", "y.jpg")), names(images));
		for (OutputContentFile f : images) {
			assertEquals("image/jpeg", f.getMimeType());
			assertArrayEquals(bytes(f.getFileName().equals("x.jpg") ? "img-x" : "img-y"), f.getFile().toByteArray());
		}

		// store isolation
		assertNull(contentAssets.getFile(otherStore, NO_PATH, FileContentType.IMAGE, "x.jpg"));
		assertTrue(contentAssets.getFileNames(otherStore, NO_PATH, FileContentType.IMAGE).isEmpty());
		assertTrue(contentAssets.getFiles(otherStore, NO_PATH, FileContentType.IMAGE).isEmpty());

		// remove one file
		contentAssets.removeFile(store, FileContentType.IMAGE, "x.jpg", NO_PATH);
		assertNull(contentAssets.getFile(store, NO_PATH, FileContentType.IMAGE, "x.jpg"));
		assertEquals(new HashSet<>(Arrays.asList("y.jpg")),
				new HashSet<>(contentAssets.getFileNames(store, NO_PATH, FileContentType.IMAGE)));

		// removeFiles removes a key on the root node, so nothing is removed
		contentAssets.removeFiles(store, NO_PATH);
		assertArrayEquals(bytes("img-y"),
				contentAssets.getFile(store, NO_PATH, FileContentType.IMAGE, "y.jpg").getFile().toByteArray());

		// folders: addFolder creates nodes only; listFolders and removeFolder are not implemented
		contentAssets.addFolder(store, "folder", Optional.of("sub"));
		contentAssets.addFolder(store, "folder2", NO_PATH);
		assertNull(contentAssets.listFolders(store, NO_PATH));
		contentAssets.removeFolder(store, "folder", NO_PATH);
		assertEquals(new HashSet<>(Arrays.asList("y.jpg")),
				new HashSet<>(contentAssets.getFileNames(store, NO_PATH, FileContentType.IMAGE)));
	}

	/** ContentImagesTest flow: store logo through ContentService. */
	@Test
	public void storeLogoThroughContentService() throws Exception {
		String store = uniqueCode("LOGO");
		byte[] icon;
		try (InputStream in = getClass().getClassLoader().getResourceAsStream("img/icon.png")) {
			icon = IOUtils.toByteArray(in);
		}
		InputContentFile logo = new InputContentFile();
		logo.setFileName("icon.png");
		logo.setFile(new ByteArrayInputStream(icon));
		contentService.addLogo(store, logo);

		OutputContentFile out = contentService.getContentFile(store, FileContentType.LOGO, "icon.png");
		assertNotNull(out);
		assertArrayEquals(icon, out.getFile().toByteArray());
		assertEquals("image/png", out.getMimeType());

		contentService.removeFile(store, FileContentType.LOGO, "icon.png");
		assertNull(contentService.getContentFile(store, FileContentType.LOGO, "icon.png"));
	}

	/** StaticContentTest flow: content image through ContentService. */
	@Test
	public void contentImageThroughContentService() throws Exception {
		String store = uniqueCode("SIMG");
		byte[] icon;
		try (InputStream in = getClass().getClassLoader().getResourceAsStream("img/icon.png")) {
			icon = IOUtils.toByteArray(in);
		}
		InputContentFile image = new InputContentFile();
		image.setFileName("icon.png");
		image.setFile(new ByteArrayInputStream(icon));
		image.setFileContentType(FileContentType.IMAGE);
		contentService.addContentFile(store, image);

		OutputContentFile out = contentService.getContentFile(store, FileContentType.IMAGE, "icon.png");
		assertArrayEquals(icon, out.getFile().toByteArray());
		assertEquals(Arrays.asList("icon.png"), contentService.getContentFilesNames(store, FileContentType.IMAGE));

		contentService.removeFile(store, FileContentType.IMAGE, "icon.png");
		assertNull(contentService.getContentFile(store, FileContentType.IMAGE, "icon.png"));
	}
}
