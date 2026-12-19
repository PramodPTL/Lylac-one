package com.salesmanager.shop.filter;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Uploaded files are served from the API's own origin under /static, which the security chains
 * ignore, so they get no security headers there. An uploaded file must never run as part of that
 * origin: the type comes from the stored name and not from the request's Accept header, the browser
 * may not guess another, scripts are sandboxed, and only raster images open in the page.
 */
public class StaticContentHeadersFilter extends OncePerRequestFilter {

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		MediaType type = MediaTypeFactory.getMediaType(request.getRequestURI())
				.orElse(MediaType.APPLICATION_OCTET_STREAM);
		response.setContentType(type.toString());
		response.setHeader("X-Content-Type-Options", "nosniff");
		response.setHeader("Content-Security-Policy", "sandbox");
		if (!"image".equals(type.getType()) || type.getSubtype().startsWith("svg")) {
			// a stylesheet or an <img> still loads; only opening the address directly downloads
			response.setHeader("Content-Disposition", "attachment");
		}
		chain.doFilter(request, response);
	}

}
