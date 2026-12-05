import { AfterViewInit, Component, computed, inject, OnDestroy, signal } from '@angular/core';
import * as L from 'leaflet';
import { Subscription } from 'rxjs';
import { LocationHubService } from '../../services/location-hub.service';
import { AuthService } from '../../services/auth.service';
import { LocationUpdate } from '../../interface/dtos/location-update';
import { cartoBaseMapsApiKey } from '../../../environment/environment';

interface MarkerEntry {
  marker: L.Marker;
  lastUpdated: Date;
  userName: string;
  isSelf: boolean;
  isOnline: boolean;
}

export type FriendFilter = 'online' | 'all';
const FILTER_STORAGE_KEY = 'map.friendFilter';

@Component({
  selector: 'app-map',
  imports: [],
  templateUrl: './map.html',
  styleUrl: './map.css'
})
export class MapComponent implements AfterViewInit, OnDestroy {

  private map!: L.Map;
  private entries = new Map<string, MarkerEntry>();
  private locationHub = inject(LocationHubService);
  private authService = inject(AuthService);
  private tooltipTimer?: ReturnType<typeof setInterval>;
  private subs = new Subscription();

  filter = signal<FriendFilter>(this.loadFilter());
  onlineFriendCount = signal(0);
  totalFriendCount = signal(0);
  visibleFriendCount = computed(() =>
    this.filter() === 'online' ? this.onlineFriendCount() : this.totalFriendCount()
  );

  ngAfterViewInit(): void {
    this.initMap();

    // Restore already-cached friend locations
    this.locationHub.getLocationSnapshot().forEach(loc => this.upsertMarker(loc, false));

    // Restore own cached location
    const selfSnap = this.locationHub.getSelfSnapshot();
    if (selfSnap) this.upsertMarker(selfSnap, true);

    // Live updates
    // Kept in `subs` so they are released on destroy; previously each visit to the map
    // added another subscription that kept drawing on a removed Leaflet map
    this.subs.add(this.locationHub.locationUpdates$.subscribe(loc => this.upsertMarker(loc, false)));
    this.subs.add(this.locationHub.selfLocation$.subscribe(loc => this.upsertMarker(loc, true)));

    // Refresh tooltip timestamps every 30 s
    this.tooltipTimer = setInterval(() => this.refreshTooltips(), 30_000);
  }

  // ── Map init ──────────────────────────────────────────────────────────────

  private initMap(): void {
    this.map = L.map('map', { zoomControl: false }).setView([20, 78], 5);

    L.tileLayer(`https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png?key=${cartoBaseMapsApiKey}`, {
      attribution:
        '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> ' +
        '&copy; <a href="https://carto.com/attributions">CARTO</a>',
      subdomains: 'abcd',
      maxZoom: 19
    }).addTo(this.map);

    L.control.zoom({ position: 'bottomright' }).addTo(this.map);
  }

  // ── Marker management ─────────────────────────────────────────────────────

  private upsertMarker(loc: LocationUpdate, isSelf: boolean): void {
    const coord: [number, number] = [loc.coordinate.latitude, loc.coordinate.longitude];
    const lastUpdated = loc.lastUpdated ? new Date(loc.lastUpdated) : new Date();
    const isOnline = isSelf || (loc.isOnline ?? true);
    const tip = this.tooltipHtml(loc.userName, lastUpdated, isSelf, isOnline);

    let entry = this.entries.get(loc.userId);
    if (entry) {
      entry.marker.setLatLng(coord);
      entry.lastUpdated = lastUpdated;
      if (entry.isOnline !== isOnline) {
        entry.isOnline = isOnline;
        entry.marker.setIcon(this.buildIcon(loc.userName, isSelf, isOnline));
        entry.marker.setZIndexOffset(isOnline ? 1000 : 0);
      }
      entry.marker.setTooltipContent(tip);
    } else {
      const icon = this.buildIcon(loc.userName, isSelf, isOnline);
      const marker = L.marker(coord, { icon, zIndexOffset: isOnline ? 1000 : 0 })
        .bindTooltip(tip, {
          permanent: true,
          direction: 'top',
          offset: [0, -22],
          className: 'lt-tooltip'
        });
      entry = { marker, lastUpdated, userName: loc.userName, isSelf, isOnline };
      this.entries.set(loc.userId, entry);
    }
    this.applyVisibility(entry);
    this.updateCounts();
  }

  /** Self is always shown; offline friends only under "All friends". */
  private isVisible(entry: MarkerEntry): boolean {
    return entry.isSelf || entry.isOnline || this.filter() === 'all';
  }

  private applyVisibility(entry: MarkerEntry): void {
    const onMap = this.map.hasLayer(entry.marker);
    const shouldShow = this.isVisible(entry);
    if (shouldShow && !onMap) entry.marker.addTo(this.map);
    if (!shouldShow && onMap) entry.marker.remove();
  }

  private updateCounts(): void {
    const friends = [...this.entries.values()].filter(e => !e.isSelf);
    this.totalFriendCount.set(friends.length);
    this.onlineFriendCount.set(friends.filter(e => e.isOnline).length);
  }

  private buildIcon(userName: string, isSelf: boolean, isOnline: boolean): L.DivIcon {
    const initials = userName.split(/[\s_@]/).map(w => w[0] ?? '').join('').slice(0, 2).toUpperCase();
    const color = isSelf ? '#34d399' : this.colorFor(userName);
    const bg = isSelf ? 'rgba(52,211,153,0.15)' : `${color}18`;

    return L.divIcon({
      className: '',
      html: `
        <div class="lt-marker-outer${isOnline ? '' : ' offline'}">
          <div class="lt-marker-ring" style="color:${color}"></div>
          <div class="lt-marker-dot" style="color:${color};background:${bg}">
            ${initials}
          </div>
        </div>`,
      iconSize: [40, 40],
      iconAnchor: [20, 20]
    });
  }

  private tooltipHtml(userName: string, lastUpdated: Date, isSelf: boolean, isOnline: boolean): string {
    const timeLabel = this.timeAgo(lastUpdated);
    const nameHtml = isSelf
      ? `<b>${userName}</b> <span style="color:#34d399;font-size:10px">(you)</span>`
      : `<b>${userName}</b>`;
    const statusHtml = isOnline
      ? `<div style="color:#22d3ee;font-size:10px;margin-top:1px">${timeLabel}</div>`
      : `<div style="color:#94a3b8;font-size:10px;margin-top:1px">Offline · last seen ${timeLabel}</div>`;
    return `<div>${nameHtml}</div>${statusHtml}`;
  }

  private refreshTooltips(): void {
    this.entries.forEach(e =>
      e.marker.setTooltipContent(this.tooltipHtml(e.userName, e.lastUpdated, e.isSelf, e.isOnline))
    );
  }

  // ── Public actions (bound in template) ───────────────────────────────────

  setFilter(filter: FriendFilter): void {
    if (this.filter() === filter) return;
    this.filter.set(filter);
    try { localStorage.setItem(FILTER_STORAGE_KEY, filter); } catch { /* storage unavailable */ }
    this.entries.forEach(e => this.applyVisibility(e));
  }

  fitAllMarkers(): void {
    const visible = [...this.entries.values()].filter(e => this.isVisible(e));
    if (visible.length === 0) return;
    const group = L.featureGroup(visible.map(e => e.marker));
    this.map.fitBounds(group.getBounds(), { padding: [70, 70], maxZoom: 14 });
  }

  centerOnSelf(): void {
    const user = this.authService.getCurrentUser();
    if (!user) return;
    const self = [...this.entries.values()].find(e => e.isSelf);
    if (self) {
      this.map.flyTo(self.marker.getLatLng(), 14, { duration: 1.2 });
    }
  }

  // ── Helpers ───────────────────────────────────────────────────────────────

  private loadFilter(): FriendFilter {
    try {
      return localStorage.getItem(FILTER_STORAGE_KEY) === 'online' ? 'online' : 'all';
    } catch {
      return 'all';
    }
  }

  private colorFor(name: string): string {
    const palette = ['#22d3ee', '#a78bfa', '#f472b6', '#fb923c', '#818cf8', '#4ade80', '#facc15', '#e879f9'];
    let h = 0;
    for (let i = 0; i < name.length; i++) h = (name.charCodeAt(i) + ((h << 5) - h)) | 0;
    return palette[Math.abs(h) % palette.length];
  }

  private timeAgo(date: Date): string {
    const s = Math.floor((Date.now() - date.getTime()) / 1000);
    if (s < 30)  return 'just now';
    if (s < 60)  return `${s}s ago`;
    const m = Math.floor(s / 60);
    if (m < 60)  return `${m}m ago`;
    const h = Math.floor(m / 60);
    if (h < 24)  return `${h}h ago`;
    return `${Math.floor(h / 24)}d ago`;
  }

  ngOnDestroy(): void {
    if (this.tooltipTimer) clearInterval(this.tooltipTimer);
    this.subs.unsubscribe();
    this.map?.remove();
    // Connection lifecycle is owned by Home — do NOT stop it here
  }
}
