package com.crime_report.modules.reportCase.service;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

@Component
public class NoteHtmlSanitizer {

	private static final Safelist SAFELIST = Safelist.basic()
			.addTags("h1", "h2", "h3", "u")
			.addAttributes("a", "href", "title", "target", "rel");

	public String sanitize(String rawHtml) {
		if (rawHtml == null) {
			return "";
		}
		String cleaned = Jsoup.clean(rawHtml, "", SAFELIST, new Document.OutputSettings().prettyPrint(false));
		cleaned = enforceSafeLinkTargets(cleaned);
		return cleaned.trim();
	}

	private static String enforceSafeLinkTargets(String html) {
		if (html == null || html.isBlank()) {
			return html;
		}
		Document doc = Jsoup.parseBodyFragment(html);
		for (Element link : doc.select("a[target]")) {
			link.attr("rel", "noopener noreferrer");
		}
		return doc.body().html();
	}

	public boolean hasVisibleText(String sanitizedHtml) {
		if (sanitizedHtml == null || sanitizedHtml.isBlank()) {
			return false;
		}
		String text = Jsoup.parse(sanitizedHtml).text();
		return text != null && !text.isBlank();
	}
}
