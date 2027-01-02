package com.salesmanager.test.modules.aws;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.cms.content.aws.S3StaticContentAssetsManagerImpl;
import com.salesmanager.core.business.modules.cms.impl.CMSManager;
import com.salesmanager.core.business.modules.cms.product.aws.S3ProductContentFileManager;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.image.ProductImage;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.ImageContentFile;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.content.OutputContentFile;
import com.salesmanager.core.model.merchant.MerchantStore;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * The two S3 CMS managers on AWS SDK v2 with a mocked S3Client (no network, no credentials):
 * bucket, keys, content types and bytes are the ones the SDK v1 code used. No object carries an ACL,
 * because new buckets refuse one.
 */
public class S3AssetsManagersTest {

	private S3Client s3;
	private S3StaticContentAssetsManagerImpl content;
	private S3ProductContentFileManager products;

	@BeforeEach
	public void setUp() {
		s3 = mock(S3Client.class);
		content = new S3StaticContentAssetsManagerImpl() {
			private static final long serialVersionUID = 1L;

			@Override
			protected S3Client s3Client() {
				return s3;
			}
		};
		content.setCmsManager(cms("lylac-bucket"));
		products = new S3ProductContentFileManager() {
			private static final long serialVersionUID = 1L;

			@Override
			protected S3Client s3Client() {
				return s3;
			}
		};
		products.setCmsManager(cms("lylac-products"));
	}

	@Test
	public void contentAddFileWritesTheObjectUnderTheStoreAndTypeWithoutAnAcl() throws Exception {
		content.addFile("STORE1", Optional.empty(), input(FileContentType.LOGO, "logo.png", "image/png", "png-bytes"));

		ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
		ArgumentCaptor<RequestBody> body = ArgumentCaptor.forClass(RequestBody.class);
		verify(s3).putObject(request.capture(), body.capture());
		assertEquals("lylac-bucket", request.getValue().bucket());
		assertEquals("files/STORE1/LOGO/logo.png", request.getValue().key());
		assertEquals("image/png", request.getValue().contentType());
		assertNull(request.getValue().acl());
		assertArrayEquals("png-bytes".getBytes(StandardCharsets.UTF_8), bytes(body.getValue()));
		verify(s3).close();
	}

	@Test
	public void contentImagesSitDirectlyUnderTheStoreAndDefaultToOctetStream() throws Exception {
		content.addFile("STORE1", Optional.empty(), input(FileContentType.IMAGE, "x.jpg", null, "x"));

		ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
		verify(s3).putObject(request.capture(), any(RequestBody.class));
		assertEquals("files/STORE1/x.jpg", request.getValue().key());
		assertEquals("application/octet-stream", request.getValue().contentType());
	}

	@Test
	public void contentBucketDefaultsToShopizer() throws Exception {
		content.setCmsManager(cms(""));
		content.removeFile("STORE1", FileContentType.LOGO, "logo.png", Optional.empty());

		ArgumentCaptor<DeleteObjectRequest> request = ArgumentCaptor.forClass(DeleteObjectRequest.class);
		verify(s3).deleteObject(request.capture());
		assertEquals("shopizer", request.getValue().bucket());
		assertEquals("files/STORE1/LOGO/logo.png", request.getValue().key());
	}

	@Test
	public void contentGetFileReadsTheObject() throws Exception {
		when(s3.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(objectBytes("logo"));

		OutputContentFile file = content.getFile("STORE1", Optional.empty(), FileContentType.LOGO, "logo.png");

		ArgumentCaptor<GetObjectRequest> request = ArgumentCaptor.forClass(GetObjectRequest.class);
		verify(s3).getObjectAsBytes(request.capture());
		assertEquals("lylac-bucket", request.getValue().bucket());
		assertEquals("files/STORE1/LOGO/logo.png", request.getValue().key());
		assertArrayEquals("logo".getBytes(StandardCharsets.UTF_8), file.getFile().toByteArray());
	}

	@Test
	public void contentMissingObjectBecomesAServiceException() {
		when(s3.getObjectAsBytes(any(GetObjectRequest.class))).thenThrow(NoSuchKeyException.builder().message("missing").build());

		assertThrows(ServiceException.class,
				() -> content.getFile("STORE1", Optional.empty(), FileContentType.LOGO, "missing.png"));
		verify(s3).close();
	}

	@Test
	public void contentFileNamesSkipSubFoldersAndUnknownTypes() throws Exception {
		when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(listing(
				"files/STORE1/a.jpg", "files/STORE1/sub/b.jpg", "files/STORE1/noextension", "files/STORE1/c.png"));

		List<String> names = content.getFileNames("STORE1", Optional.empty(), FileContentType.IMAGE);

		ArgumentCaptor<ListObjectsV2Request> request = ArgumentCaptor.forClass(ListObjectsV2Request.class);
		verify(s3).listObjectsV2(request.capture());
		assertEquals("lylac-bucket", request.getValue().bucket());
		assertEquals("files/STORE1/", request.getValue().prefix());
		assertEquals(Arrays.asList("a.jpg", "c.png"), names);
	}

	@Test
	public void contentFileNamesAreNullWhenTheStoreHasNoObjects() throws Exception {
		when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(listing());

		assertNull(content.getFileNames("STORE1", Optional.empty(), FileContentType.IMAGE));
	}

	@Test
	public void contentGetFilesReadsEveryTypedObjectUnderThePrefix() throws Exception {
		when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(listing("files/STORE1/LOGO/a.png"));
		when(s3.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(objectBytes("a"));

		List<OutputContentFile> files = content.getFiles("STORE1", Optional.empty(), FileContentType.LOGO);

		ArgumentCaptor<ListObjectsV2Request> list = ArgumentCaptor.forClass(ListObjectsV2Request.class);
		verify(s3).listObjectsV2(list.capture());
		assertEquals("files/STORE1/LOGO/", list.getValue().prefix());
		ArgumentCaptor<GetObjectRequest> get = ArgumentCaptor.forClass(GetObjectRequest.class);
		verify(s3).getObjectAsBytes(get.capture());
		assertEquals("files/STORE1/LOGO/a.png", get.getValue().key());
		assertEquals(1, files.size());
		assertArrayEquals("a".getBytes(StandardCharsets.UTF_8), files.get(0).getFile().toByteArray());
	}

	@Test
	public void contentRemoveFilesDeletesTheStoreKeyOnly() throws Exception {
		content.removeFiles("STORE1", Optional.empty());

		ArgumentCaptor<DeleteObjectRequest> request = ArgumentCaptor.forClass(DeleteObjectRequest.class);
		verify(s3).deleteObject(request.capture());
		assertEquals("files/STORE1/", request.getValue().key());
	}

	@Test
	public void productImagesGoToSmallAndLargeKeys() throws Exception {
		products.addProductImage(productImage("STORE1", "SKU-1", "p.jpg"), image(FileContentType.PRODUCT, "image/jpeg", "small"));
		products.addProductImage(productImage("STORE1", "SKU-1", "p.jpg"), image(FileContentType.PRODUCTLG, "image/jpeg", "large"));

		ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
		ArgumentCaptor<RequestBody> body = ArgumentCaptor.forClass(RequestBody.class);
		verify(s3, atLeastOnce()).putObject(request.capture(), body.capture());
		assertEquals("lylac-products", request.getAllValues().get(0).bucket());
		assertEquals("products/STORE1/SKU-1/SMALL/p.jpg", request.getAllValues().get(0).key());
		assertEquals("products/STORE1/SKU-1/LARGE/p.jpg", request.getAllValues().get(1).key());
		assertEquals("image/jpeg", request.getAllValues().get(0).contentType());
		assertNull(request.getAllValues().get(0).acl());
		assertNull(request.getAllValues().get(1).acl());
		assertArrayEquals("large".getBytes(StandardCharsets.UTF_8), bytes(body.getAllValues().get(1)));
	}

	@Test
	public void productBucketDefaultsToShopizerContent() throws Exception {
		products.setCmsManager(cms(null));
		products.removeProductImages(productImage("STORE1", "SKU-1", "p.jpg").getProduct());

		ArgumentCaptor<DeleteObjectRequest> request = ArgumentCaptor.forClass(DeleteObjectRequest.class);
		verify(s3).deleteObject(request.capture());
		assertEquals("shopizer-content", request.getValue().bucket());
		assertEquals("products/STORE1/SKU-1/", request.getValue().key());
	}

	@Test
	public void productRemoveImageDeletesBothSizes() throws Exception {
		products.removeProductImage(productImage("STORE1", "SKU-1", "p.jpg"));

		ArgumentCaptor<DeleteObjectRequest> request = ArgumentCaptor.forClass(DeleteObjectRequest.class);
		verify(s3, times(2)).deleteObject(request.capture());
		assertEquals(Arrays.asList("products/STORE1/SKU-1/SMALL/p.jpg", "products/STORE1/SKU-1/LARGE/p.jpg"),
				request.getAllValues().stream().map(DeleteObjectRequest::key).toList());
		assertEquals("lylac-products", request.getAllValues().get(0).bucket());
	}

	@Test
	public void productGetImagesListsTheStorePrefix() throws Exception {
		when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(listing("products/STORE1/SKU-1/SMALL/p.jpg"));
		when(s3.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(objectBytes("img"));

		List<OutputContentFile> images = products.getImages("STORE1", FileContentType.PRODUCT);

		ArgumentCaptor<ListObjectsV2Request> request = ArgumentCaptor.forClass(ListObjectsV2Request.class);
		verify(s3).listObjectsV2(request.capture());
		assertEquals("products/STORE1/", request.getValue().prefix());
		assertEquals(1, images.size());
	}

	private static CMSManager cms(String root) {
		return new CMSManager() {
			@Override
			public String getRootName() {
				return root;
			}

			@Override
			public String getLocation() {
				return "ap-south-1";
			}
		};
	}

	private static InputContentFile input(FileContentType type, String name, String mime, String data) {
		InputContentFile f = new InputContentFile();
		f.setFileContentType(type);
		f.setFileName(name);
		f.setMimeType(mime);
		f.setFile(new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8)));
		return f;
	}

	private static ImageContentFile image(FileContentType type, String mime, String data) {
		ImageContentFile f = new ImageContentFile();
		f.setFileContentType(type);
		f.setMimeType(mime);
		f.setFile(new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8)));
		return f;
	}

	private static ProductImage productImage(String store, String sku, String name) {
		MerchantStore merchant = new MerchantStore();
		merchant.setCode(store);
		Product product = new Product();
		product.setSku(sku);
		product.setMerchantStore(merchant);
		ProductImage image = new ProductImage();
		image.setProduct(product);
		image.setProductImage(name);
		return image;
	}

	private static ListObjectsV2Response listing(String... keys) {
		return ListObjectsV2Response.builder()
				.contents(Arrays.stream(keys).map(k -> S3Object.builder().key(k).build()).toArray(S3Object[]::new))
				.build();
	}

	private static ResponseBytes<GetObjectResponse> objectBytes(String data) {
		return ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), data.getBytes(StandardCharsets.UTF_8));
	}

	private static byte[] bytes(RequestBody body) throws Exception {
		try (InputStream in = body.contentStreamProvider().newStream()) {
			return in.readAllBytes();
		}
	}
}
