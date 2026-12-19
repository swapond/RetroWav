import { detectFormatLabel, parseFilenameMetadata } from '../utils/format';

export interface ExtractedMetadata {
  title: string;
  artist: string;
  album: string;
  duration: number;
  format: string;
  sampleRate?: number;
  bitrateKbps?: number;
  coverArt?: string;
}

function bytesToBase64(bytes: Uint8Array): string {
  const chunk = 0x8000;
  let binary = '';
  for (let i = 0; i < bytes.length; i += chunk) {
    binary += String.fromCharCode(...bytes.subarray(i, i + chunk));
  }
  return btoa(binary);
}

function readSynchsafeInt(view: DataView, offset: number): number {
  return (
    ((view.getUint8(offset) & 0x7f) << 21) |
    ((view.getUint8(offset + 1) & 0x7f) << 14) |
    ((view.getUint8(offset + 2) & 0x7f) << 7) |
    (view.getUint8(offset + 3) & 0x7f)
  );
}

function decodeTextBytes(bytes: Uint8Array, encoding: number): string {
  try {
    if (encoding === 0) {
      return new TextDecoder('iso-8859-1').decode(bytes).replace(/\0/g, '').trim();
    }
    if (encoding === 1) {
      // UTF-16 with optional BOM
      return new TextDecoder('utf-16').decode(bytes).replace(/\0/g, '').trim();
    }
    if (encoding === 2) {
      return new TextDecoder('utf-16be').decode(bytes).replace(/\0/g, '').trim();
    }
    return new TextDecoder('utf-8').decode(bytes).replace(/\0/g, '').trim();
  } catch {
    return new TextDecoder('utf-8', { fatal: false }).decode(bytes).replace(/\0/g, '').trim();
  }
}

function findNullTerminator(bytes: Uint8Array, start: number, doubleByte: boolean): number {
  if (!doubleByte) {
    for (let i = start; i < bytes.length; i++) {
      if (bytes[i] === 0) return i;
    }
    return bytes.length;
  }
  for (let i = start; i + 1 < bytes.length; i += 2) {
    if (bytes[i] === 0 && bytes[i + 1] === 0) return i;
  }
  return bytes.length;
}

function parseId3v2(buffer: ArrayBuffer): Partial<ExtractedMetadata> {
  const result: Partial<ExtractedMetadata> = {};
  if (buffer.byteLength < 10) return result;
  const view = new DataView(buffer);
  const bytes = new Uint8Array(buffer);

  if (bytes[0] !== 0x49 || bytes[1] !== 0x44 || bytes[2] !== 0x33) {
    return result;
  }

  const versionMajor = bytes[3];
  const tagSize = readSynchsafeInt(view, 6);
  const tagEnd = Math.min(buffer.byteLength, 10 + tagSize);

  let offset = 10;
  // Skip extended header if flagged
  if ((bytes[5] & 0x40) !== 0 && offset + 4 <= tagEnd) {
    const extSize = versionMajor === 4 ? readSynchsafeInt(view, offset) : view.getUint32(offset);
    offset += Math.max(4, extSize);
  }

  while (offset + 10 <= tagEnd) {
    const id = String.fromCharCode(bytes[offset], bytes[offset + 1], bytes[offset + 2], bytes[offset + 3]);
    if (!/^[A-Z0-9]{4}$/.test(id)) break;

    const frameSize =
      versionMajor === 4 ? readSynchsafeInt(view, offset + 4) : view.getUint32(offset + 4);
    if (frameSize <= 0 || offset + 10 + frameSize > tagEnd) break;

    const payload = bytes.subarray(offset + 10, offset + 10 + frameSize);
    if (id === 'TIT2' && payload.length > 1) {
      result.title = decodeTextBytes(payload.subarray(1), payload[0]);
    } else if (id === 'TPE1' && payload.length > 1) {
      result.artist = decodeTextBytes(payload.subarray(1), payload[0]);
    } else if (id === 'TALB' && payload.length > 1) {
      result.album = decodeTextBytes(payload.subarray(1), payload[0]);
    } else if (id === 'APIC' && payload.length > 4 && !result.coverArt) {
      const encoding = payload[0];
      const mimeEnd = findNullTerminator(payload, 1, false);
      let mime = decodeTextBytes(payload.subarray(1, mimeEnd), 0) || 'image/jpeg';
      if (mime === 'image/jpg') mime = 'image/jpeg';
      const picTypeOffset = mimeEnd + 1;
      if (picTypeOffset < payload.length) {
        const isUtf16 = encoding === 1 || encoding === 2;
        const descStart = picTypeOffset + 1;
        const descEnd = findNullTerminator(payload, descStart, isUtf16);
        const imgStart = descEnd + (isUtf16 ? 2 : 1);
        if (imgStart < payload.length) {
          const imgBytes = payload.subarray(imgStart);
          // Limit cover art to 1.2 MB to keep IndexedDB nimble
          if (imgBytes.length > 64 && imgBytes.length < 1_200_000) {
            result.coverArt = `data:${mime};base64,${bytesToBase64(imgBytes)}`;
          }
        }
      }
    }

    offset += 10 + frameSize;
  }

  return result;
}

function parseFlacMetadata(buffer: ArrayBuffer): Partial<ExtractedMetadata> {
  const result: Partial<ExtractedMetadata> = {};
  if (buffer.byteLength < 8) return result;
  const view = new DataView(buffer);
  const bytes = new Uint8Array(buffer);

  // "fLaC"
  if (bytes[0] !== 0x66 || bytes[1] !== 0x4c || bytes[2] !== 0x61 || bytes[3] !== 0x43) {
    return result;
  }

  let offset = 4;
  while (offset + 4 <= buffer.byteLength) {
    const header = bytes[offset];
    const isLast = (header & 0x80) !== 0;
    const blockType = header & 0x7f;
    const blockLen = (bytes[offset + 1] << 16) | (bytes[offset + 2] << 8) | bytes[offset + 3];
    const blockStart = offset + 4;
    if (blockStart + blockLen > buffer.byteLength) break;

    if (blockType === 0 && blockLen >= 18) {
      // STREAMINFO sample rate (20 bits starting at byte 10)
      const sr =
        (bytes[blockStart + 10] << 12) |
        (bytes[blockStart + 11] << 4) |
        ((bytes[blockStart + 12] & 0xf0) >> 4);
      if (sr > 0) result.sampleRate = sr;
    } else if (blockType === 4) {
      // VORBIS_COMMENT
      try {
        let p = blockStart;
        const vendorLen = view.getUint32(p, true);
        p += 4 + vendorLen;
        if (p + 4 <= blockStart + blockLen) {
          const count = view.getUint32(p, true);
          p += 4;
          for (let i = 0; i < count && p + 4 <= blockStart + blockLen; i++) {
            const len = view.getUint32(p, true);
            p += 4;
            if (p + len > blockStart + blockLen) break;
            const entry = new TextDecoder('utf-8').decode(bytes.subarray(p, p + len));
            p += len;
            const eq = entry.indexOf('=');
            if (eq > 0) {
              const key = entry.slice(0, eq).toUpperCase();
              const val = entry.slice(eq + 1).trim();
              if (key === 'TITLE' && val) result.title = val;
              if (key === 'ARTIST' && val) result.artist = val;
              if (key === 'ALBUM' && val) result.album = val;
            }
          }
        }
      } catch {
        // Skip malformed Vorbis block
      }
    } else if (blockType === 6 && !result.coverArt) {
      // PICTURE
      try {
        let p = blockStart + 4; // skip picture type
        const mimeLen = view.getUint32(p);
        p += 4;
        const mime = new TextDecoder('ascii').decode(bytes.subarray(p, p + mimeLen)) || 'image/jpeg';
        p += mimeLen;
        const descLen = view.getUint32(p);
        p += 4 + descLen + 16; // skip width/height/depth/colors
        const dataLen = view.getUint32(p);
        p += 4;
        if (p + dataLen <= blockStart + blockLen && dataLen > 64 && dataLen < 1_200_000) {
          result.coverArt = `data:${mime};base64,${bytesToBase64(bytes.subarray(p, p + dataLen))}`;
        }
      } catch {
        // Skip malformed picture block
      }
    }

    offset = blockStart + blockLen;
    if (isLast) break;
  }

  return result;
}

function parseWavSampleRate(buffer: ArrayBuffer): number | undefined {
  if (buffer.byteLength < 32) return undefined;
  const bytes = new Uint8Array(buffer);
  const riff = String.fromCharCode(bytes[0], bytes[1], bytes[2], bytes[3]);
  const wave = String.fromCharCode(bytes[8], bytes[9], bytes[10], bytes[11]);
  if (riff === 'RIFF' && wave === 'WAVE') {
    const view = new DataView(buffer);
    const sr = view.getUint32(24, true);
    if (sr >= 8000 && sr <= 384000) return sr;
  }
  return undefined;
}

function probeDuration(file: Blob): Promise<number> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const audio = document.createElement('audio');
    audio.preload = 'metadata';

    const cleanup = () => {
      audio.removeEventListener('loadedmetadata', onLoad);
      audio.removeEventListener('error', onErr);
      audio.src = '';
      audio.load();
      URL.revokeObjectURL(url);
      clearTimeout(timer);
    };

    const onLoad = () => {
      const dur = Number.isFinite(audio.duration) ? audio.duration : 0;
      cleanup();
      resolve(dur);
    };

    const onErr = () => {
      cleanup();
      reject(new Error('Unsupported or unreadable audio file.'));
    };

    const timer = window.setTimeout(() => {
      cleanup();
      reject(new Error('Timed out while reading audio file.'));
    }, 6000);

    audio.addEventListener('loadedmetadata', onLoad);
    audio.addEventListener('error', onErr);
    audio.src = url;
  });
}

export async function extractAudioMetadata(file: File): Promise<ExtractedMetadata> {
  const format = detectFormatLabel(file);
  const fallback = parseFilenameMetadata(file.name);

  // Read first 2.5MB max for tags/artwork so huge FLAC files stay fast
  let tagMeta: Partial<ExtractedMetadata> = {};
  try {
    const slice = file.slice(0, Math.min(file.size, 2_500_000));
    const buffer = await slice.arrayBuffer();
    if (format === 'FLAC') {
      tagMeta = parseFlacMetadata(buffer);
    } else if (format === 'WAV' || format === 'WAVE') {
      tagMeta = { sampleRate: parseWavSampleRate(buffer) };
    } else {
      tagMeta = parseId3v2(buffer);
    }
  } catch {
    // Gracefully fall back to filename
  }

  const duration = await probeDuration(file);
  const bitrateKbps =
    duration > 0 ? Math.round((file.size * 8) / duration / 1000) : undefined;

  return {
    title: tagMeta.title || fallback.title,
    artist: tagMeta.artist || fallback.artist,
    album: tagMeta.album || 'Local Tape',
    duration,
    format,
    sampleRate: tagMeta.sampleRate,
    bitrateKbps,
    coverArt: tagMeta.coverArt,
  };
}
