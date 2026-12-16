(function (NS) {
  'use strict';

  NS.DEFAULT_PALETTE = '#38bdf8';

  NS.PALETTES = (function () {
    var lights = [0.68, 0.61, 0.54, 0.47, 0.4, 0.33, 0.26, 0.2];
    var list = [];
    for (var family = 0; family < 16; family++) {
      var hue = family * 22.5;
      for (var tone = 0; tone < 8; tone++) {
        list.push(hslToHex(hue, 0.85, lights[tone]));
      }
    }
    return list;
  })();

  function clampByte(value) {
    return Math.max(0, Math.min(255, Math.round(value)));
  }

  function hexToRgb(hex) {
    return [
      parseInt(hex.slice(1, 3), 16),
      parseInt(hex.slice(3, 5), 16),
      parseInt(hex.slice(5, 7), 16)
    ];
  }

  function rgbToHex(rgb) {
    return '#' + rgb.map(function (value) {
      var part = clampByte(value).toString(16);
      return part.length === 1 ? '0' + part : part;
    }).join('');
  }

  function rgbToHsl(r, g, b) {
    var max = Math.max(r, g, b);
    var min = Math.min(r, g, b);
    var l = (max + min) / 2;
    if (max === min) {
      return [0, 0, l];
    }
    var d = max - min;
    var s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    var h;
    if (max === r) {
      h = ((g - b) / d + (g < b ? 6 : 0)) * 60;
    } else if (max === g) {
      h = ((b - r) / d + 2) * 60;
    } else {
      h = ((r - g) / d + 4) * 60;
    }
    return [h, s, l];
  }

  function hslToRgb(h, s, l) {
    var c = (1 - Math.abs(2 * l - 1)) * s;
    var x = c * (1 - Math.abs(((h / 60) % 2) - 1));
    var m = l - c / 2;
    var r;
    var g;
    var b;
    if (h < 60) {
      r = c; g = x; b = 0;
    } else if (h < 120) {
      r = x; g = c; b = 0;
    } else if (h < 180) {
      r = 0; g = c; b = x;
    } else if (h < 240) {
      r = 0; g = x; b = c;
    } else if (h < 300) {
      r = x; g = 0; b = c;
    } else {
      r = c; g = 0; b = x;
    }
    return [
      Math.round((r + m) * 255),
      Math.round((g + m) * 255),
      Math.round((b + m) * 255)
    ];
  }

  function hslToHex(h, s, l) {
    return rgbToHex(hslToRgb(((h % 360) + 360) % 360, s, Math.max(0, Math.min(1, l))));
  }

  function shiftLightness(hex, delta) {
    var rgb = hexToRgb(hex);
    var hsl = rgbToHsl(rgb[0] / 255, rgb[1] / 255, rgb[2] / 255);
    return hslToHex(hsl[0], hsl[1], hsl[2] + delta);
  }

  NS.shiftLightness = shiftLightness;

  function channelLinear(value) {
    var v = value / 255;
    return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
  }

  function luminance(rgb) {
    return 0.2126 * channelLinear(rgb[0]) +
      0.7152 * channelLinear(rgb[1]) +
      0.0722 * channelLinear(rgb[2]);
  }

  // Darkens the accent only as far as white text needs for about 5:1 contrast.
  function fillColour(rgb) {
    var hsl = rgbToHsl(rgb[0] / 255, rgb[1] / 255, rgb[2] / 255);
    var level = hsl[2];
    var candidate = hslToRgb(hsl[0], hsl[1], level);
    while (level > 0.05 && luminance(candidate) > 0.16) {
      level -= 0.01;
      candidate = hslToRgb(hsl[0], hsl[1], level);
    }
    return candidate;
  }

  NS.applyTheme = function (palette, backdrop) {
    var hex = /^#[0-9a-f]{6}$/.test(palette || '') ? palette : NS.DEFAULT_PALETTE;
    var rgb = hexToRgb(hex);
    var hsl = rgbToHsl(rgb[0] / 255, rgb[1] / 255, rgb[2] / 255);
    var secondary = hslToRgb(hsl[0], hsl[1], Math.max(0.2, hsl[2] - 0.18));
    var fill = fillColour(rgb);
    var root = document.documentElement.style;
    root.setProperty('--accent', hex);
    root.setProperty('--accent-rgb', rgb[0] + ', ' + rgb[1] + ', ' + rgb[2]);
    root.setProperty('--accent-fill', rgbToHex(fill));
    root.setProperty('--accent-fill-rgb', fill[0] + ', ' + fill[1] + ', ' + fill[2]);
    root.setProperty('--secondary', rgbToHex(secondary));
    root.setProperty('--secondary-rgb', secondary[0] + ', ' + secondary[1] + ', ' + secondary[2]);
    if (backdrop) {
      backdrop.style.background =
        'radial-gradient(circle at 86% 3%, rgba(' + rgb.join(', ') + ', 0.2) 0, transparent 360px),' +
        'radial-gradient(circle at 4% 94%, rgba(' + secondary.join(', ') + ', 0.2) 0, transparent 300px),' +
        '#000000';
    }
  };
})(window.NS = window.NS || {});
