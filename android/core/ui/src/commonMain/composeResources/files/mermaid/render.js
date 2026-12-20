// Renders Mermaid sources to PNG images for the app, one request at a time.
// The app calls window.ocRender, or window.ocExport to save or share a diagram, and gets the
// result through the OcMermaid bridge: done(id, data, scale) or fail(id, message), where data is
// a base64 PNG, or the SVG document for an SVG export.
(function () {
  "use strict";

  const SVG_NS = "http://www.w3.org/2000/svg";
  // Room around an exported diagram, in diagram units, so it does not touch the edges of the file.
  const EXPORT_MARGIN = 16;
  let counter = 0;

  function svgSize(svg) {
    const box = svg.viewBox && svg.viewBox.baseVal;
    if (box && box.width > 0 && box.height > 0) return { x: box.x, y: box.y, width: box.width, height: box.height };
    const width = parseFloat(svg.getAttribute("width"));
    const height = parseFloat(svg.getAttribute("height"));
    if (width > 0 && height > 0) return { x: 0, y: 0, width, height };
    throw new Error("The diagram has no size");
  }

  function loadImage(url) {
    return new Promise((resolve, reject) => {
      const image = new Image();
      image.onload = () => resolve(image);
      image.onerror = () => reject(new Error("The diagram could not be drawn"));
      image.src = url;
    });
  }

  // The SVG Mermaid drew, at its own size plus [margin] around it, over [background] when there is one.
  function standalone(markup, background, margin) {
    const doc = new DOMParser().parseFromString(markup, "image/svg+xml");
    const svg = doc.documentElement;
    if (svg.nodeName !== "svg") throw new Error("Not an SVG");
    const drawn = svgSize(svg);
    const size = { x: drawn.x - margin, y: drawn.y - margin, width: drawn.width + 2 * margin, height: drawn.height + 2 * margin };
    if (margin > 0) svg.setAttribute("viewBox", [size.x, size.y, size.width, size.height].join(" "));
    svg.setAttribute("width", String(size.width));
    svg.setAttribute("height", String(size.height));
    svg.style.removeProperty("max-width");
    if (background) {
      svg.style.removeProperty("background-color");
      const rect = doc.createElementNS(SVG_NS, "rect");
      rect.setAttribute("x", String(size.x));
      rect.setAttribute("y", String(size.y));
      rect.setAttribute("width", String(size.width));
      rect.setAttribute("height", String(size.height));
      rect.setAttribute("fill", background);
      // Inline, so no rule of the diagram's own stylesheet restyles it.
      rect.setAttribute("style", "fill:" + background + ";stroke:none");
      svg.insertBefore(rect, svg.firstChild);
    }
    return { svg, width: size.width, height: size.height };
  }

  // The SVG drawn on a canvas [scale] times its size, within [maxPixels] and [maxSide].
  async function rasterize(diagram, scale, maxPixels, maxSide) {
    const { svg, width, height } = diagram;
    const fit = Math.min(scale, Math.sqrt(maxPixels / (width * height)), maxSide / width, maxSide / height);
    const canvas = document.createElement("canvas");
    canvas.width = Math.max(1, Math.round(width * fit));
    canvas.height = Math.max(1, Math.round(height * fit));
    const xml = new XMLSerializer().serializeToString(svg);
    const image = await loadImage("data:image/svg+xml;charset=utf-8," + encodeURIComponent(xml));
    canvas.getContext("2d").drawImage(image, 0, 0, canvas.width, canvas.height);
    const png = canvas.toDataURL("image/png");
    return { png: png.substring(png.indexOf(",") + 1), scale: canvas.width / width };
  }

  async function run(id, source, config, draw) {
    const elementId = "oc-mermaid-" + ++counter;
    try {
      mermaid.initialize(Object.assign({ startOnLoad: false, securityLevel: "strict", suppressErrorRendering: true }, config));
      const { svg } = await mermaid.render(elementId, source);
      const result = await draw(svg);
      OcMermaid.done(String(id), result.data, String(result.scale));
    } catch (e) {
      OcMermaid.fail(String(id), String((e && e.message) || e));
    } finally {
      for (const leftover of document.querySelectorAll("#" + elementId + ", #d" + elementId)) leftover.remove();
    }
  }

  window.ocRender = function (id, source, config, scale, maxPixels, maxSide) {
    return run(id, source, config, async (svg) => {
      const result = await rasterize(standalone(svg, null, 0), scale, maxPixels, maxSide);
      return { data: result.png, scale: result.scale };
    });
  };

  // [format] is "png" or "svg"; [background] a CSS color, or null for a transparent one.
  window.ocExport = function (id, source, config, format, scale, background, maxPixels, maxSide) {
    return run(id, source, config, async (svg) => {
      const diagram = standalone(svg, background, EXPORT_MARGIN);
      if (format === "svg") {
        // Mermaid starts words after the first with a space in their own tspan; some editors drop it otherwise.
        diagram.svg.setAttributeNS("http://www.w3.org/XML/1998/namespace", "xml:space", "preserve");
        const xml = new XMLSerializer().serializeToString(diagram.svg);
        return { data: '<?xml version="1.0" encoding="UTF-8"?>\n' + xml, scale: 1 };
      }
      const result = await rasterize(diagram, scale, maxPixels, maxSide);
      return { data: result.png, scale: result.scale };
    });
  };

  OcMermaid.ready();
})();
