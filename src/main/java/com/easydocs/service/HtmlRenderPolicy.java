package com.easydocs.service;

import com.deepoove.poi.policy.AbstractRenderPolicy;
import com.deepoove.poi.render.RenderContext;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import java.math.BigInteger;

/**
 * poi-tl RenderPolicy: converts HTML (from richtext editor) into
 * formatted Word runs via direct OOXML XML manipulation.
 */
public class HtmlRenderPolicy extends AbstractRenderPolicy<String> {

    @Override
    public void doRender(RenderContext<String> context) throws Exception {
        XWPFParagraph paragraph = (XWPFParagraph) context.getRun().getParent();
        CTP ctp = paragraph.getCTP();

        // Save paragraph-level properties (indentation, alignment, etc.)
        CTPPr savedPPr = ctp.isSetPPr() ? (CTPPr) ctp.getPPr().copy() : null;

        // Remove all runs at XML level
        for (int i = ctp.sizeOfRArray() - 1; i >= 0; i--) {
            ctp.removeR(i);
        }

        if (savedPPr != null) {
            if (!ctp.isSetPPr()) ctp.addNewPPr();
            ctp.setPPr(savedPPr);
        }

        String html = context.getData();
        if (html == null || html.isBlank()) return;

        renderNode(Jsoup.parseBodyFragment(html).body(), ctp, new StyleState());
    }

    // ─── Recursive HTML → OOXML ──────────────────────────────────────────────

    private void renderNode(Node node, CTP ctp, StyleState style) {
        for (Node child : node.childNodes()) {
            if (child instanceof TextNode textNode) {
                String text = textNode.text();
                if (!text.isEmpty()) addTextRun(ctp, text, style);

            } else if (child instanceof Element el) {
                String tag = el.tagName().toLowerCase();
                StyleState next = style.withTag(tag);

                switch (tag) {
                    case "br" -> addBreak(ctp);
                    case "p", "div", "h1", "h2", "h3", "h4", "h5", "h6" -> {
                        renderNode(el, ctp, next);
                        if (el.nextElementSibling() != null) addBreak(ctp);
                    }
                    case "ul", "ol" -> renderNode(el, ctp, next);
                    case "li" -> {
                        addTextRun(ctp, "• ", next);
                        renderNode(el, ctp, next);
                        if (el.nextElementSibling() != null) addBreak(ctp);
                    }
                    default -> renderNode(el, ctp, next);
                }
            }
        }
    }

    // ─── XML helpers ─────────────────────────────────────────────────────────

    private void addTextRun(CTP ctp, String text, StyleState style) {
        CTR r = ctp.addNewR();

        if (style.hasFormatting()) {
            CTRPr rPr = r.addNewRPr();
            if (style.bold)          { rPr.addNewB(); rPr.addNewBCs(); }
            if (style.italic)        { rPr.addNewI(); rPr.addNewICs(); }
            if (style.underline)     { rPr.addNewU().setVal(STUnderline.SINGLE); }
            if (style.strikethrough) { rPr.addNewStrike(); }
            if (style.fontSize > 0)  {
                BigInteger hp = BigInteger.valueOf(style.fontSize * 2L);
                rPr.addNewSz().setVal(hp);
                rPr.addNewSzCs().setVal(hp);
            }
        }

        CTText t = r.addNewT();
        t.setStringValue(text);
    }

    private void addBreak(CTP ctp) {
        ctp.addNewR().addNewBr();
    }

    // ─── Style accumulator ───────────────────────────────────────────────────

    private static class StyleState {
        boolean bold, italic, underline, strikethrough;
        int fontSize;

        boolean hasFormatting() {
            return bold || italic || underline || strikethrough || fontSize > 0;
        }

        StyleState withTag(String tag) {
            StyleState s = new StyleState();
            s.bold          = bold          || tag.equals("strong") || tag.equals("b");
            s.italic        = italic        || tag.equals("em")     || tag.equals("i");
            s.underline     = underline     || tag.equals("u");
            s.strikethrough = strikethrough || tag.equals("s") || tag.equals("del") || tag.equals("strike");
            s.fontSize = switch (tag) {
                case "h1" -> 28;
                case "h2" -> 24;
                case "h3" -> 20;
                default   -> this.fontSize;
            };
            return s;
        }
    }
}
