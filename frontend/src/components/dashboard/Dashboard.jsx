import { useEffect, useState, useTransition } from "react";
import { useNavigate } from "react-router-dom";

import {
  ResponsiveContainer,
  LineChart,
  Line,
  XAxis,
  YAxis,
  Tooltip,
} from "recharts";

import { api, ApiError } from "../../lib/api";
import { mockEnergyFlow } from "../../lib/mockData";
import { useAppStore } from "../../store/useAppStore";

import HomeSelector from "./HomeSelector";
import AddHomeModal from "./AddHomeModal";
import House3D from "../home-detail/House3D";

import "./dashboard.css";

export default function Dashboard() {
  const [homes, setHomes] = useState([]);
  const [, startTransition] = useTransition();

  const selectedHomeId = useAppStore((s) => s.selectedHomeId);

  // Modals state
  const [isAddHomeModalOpen, setIsAddHomeModalOpen] = useState(false);

  // Live clock state
  const [timeStr, setTimeStr] = useState("");
  const [dateStr, setDateStr] = useState("");

  const pushToast = useAppStore((s) => s.pushToast);
  const navigate = useNavigate();

  useEffect(() => {
    const updateClock = () => {
      const now = new Date();

      setTimeStr(
        now.toLocaleTimeString("tr-TR", {
          hour: "2-digit",
          minute: "2-digit",
        })
      );

      setDateStr(
        now.toLocaleDateString("tr-TR", {
          day: "numeric",
          month: "long",
          year: "numeric",
          weekday: "long",
        })
      );
    };

    updateClock();

    const interval = setInterval(updateClock, 1000);

    return () => clearInterval(interval);
  }, []);

  const loadHomes = async () => {
    try {
      const rawHomes = await api.getHomes();

      if (!Array.isArray(rawHomes)) return;

      const enrichedHomes = await Promise.all(
        rawHomes.map(async (home) => {
          try {
            const [status, appliances] = await Promise.all([
              api.getHomeStatus(home.id).catch(() => null),
              api.getHomeAppliances(home.id).catch(() => []),
            ]);

            const totalWatts = (appliances || []).reduce((sum, a) => {
              const isPowered = a.poweredOn ?? true;
              const watts = Number(a.currentWatts ?? a.currentWatt ?? a.watts ?? 0);
              return sum + (isPowered ? watts : 0);
            }, 0);

            return {
              ...home,
              usedKwh: Number(status?.totalKwh ?? 0),
              usedTry: Number(status?.totalCost ?? 0),
              penaltyActive: Boolean(status?.penaltyActive),
              powerQuotaKwh: Number(home.powerQuotaKwh ?? home.quotaKwh ?? 0),
              financialQuota: Number(home.financialQuota ?? home.quotaTry ?? 0),
              appliances: appliances || [],
              currentWatts: totalWatts,
              currentKw: totalWatts / 1000,
            };
          } catch (e) {
            console.error(`Failed to enrich home ${home.id}:`, e);
            return {
              ...home,
              usedKwh: 0,
              usedTry: 0,
              penaltyActive: false,
              powerQuotaKwh: Number(home.powerQuotaKwh ?? home.quotaKwh ?? 0),
              financialQuota: Number(home.financialQuota ?? home.quotaTry ?? 0),
              appliances: [],
              currentWatts: 0,
              currentKw: 0,
            };
          }
        })
      );

      startTransition(() => {
        setHomes(enrichedHomes);
      });
    } catch (err) {
      console.error("Error loading homes in Dashboard:", err);
    }
  };

  useEffect(() => {
    loadHomes();

    const timer = setInterval(() => {
      loadHomes();
    }, 4500);

    return () => clearInterval(timer);
  }, []);

  const activeHome = selectedHomeId
    ? homes.find((h) => String(h.id) === String(selectedHomeId))
    : null;

  const displayKwh = activeHome
    ? Number(activeHome.usedKwh ?? 0)
    : homes.reduce((sum, h) => sum + Number(h.usedKwh ?? 0), 0);

  const displayQuotaKwh = activeHome
    ? Number(activeHome.powerQuotaKwh ?? activeHome.quotaKwh ?? 0)
    : homes.reduce(
        (sum, h) => sum + Number(h.powerQuotaKwh ?? h.quotaKwh ?? 0),
        0
      );

  const displayTry = activeHome
    ? Number(activeHome.usedTry ?? 0)
    : homes.reduce((sum, h) => sum + Number(h.usedTry ?? 0), 0);

  const displayQuotaTry = activeHome
    ? Number(activeHome.financialQuota ?? activeHome.quotaTry ?? 0)
    : homes.reduce(
        (sum, h) => sum + Number(h.financialQuota ?? h.quotaTry ?? 0),
        0
      );

  const totalInstantKw = activeHome
    ? Number(activeHome.currentKw ?? 0)
    : homes.reduce((sum, h) => sum + Number(h.currentKw ?? 0), 0);

  const displayKw = totalInstantKw.toFixed(2);

  const energyFlowData = mockEnergyFlow(selectedHomeId);

  const handleSelectHome = (home) => {
    if (home?.id) {
      navigate(`/home/${home.id}`);
    }
  };

  const allAppliances = activeHome
    ? activeHome.appliances || []
    : homes.flatMap((h) => h.appliances || []);

  const topDevices =
    allAppliances.length > 0
      ? allAppliances
          .slice()
          .sort((a, b) => {
            const wattsA = (a.poweredOn ?? true) ? Number(a.currentWatts ?? a.currentWatt ?? 0) : 0;
            const wattsB = (b.poweredOn ?? true) ? Number(b.currentWatts ?? b.currentWatt ?? 0) : 0;
            return wattsB - wattsA;
          })
          .slice(0, 4)
          .map((a) => {
            const watts = (a.poweredOn ?? true) ? Number(a.currentWatts ?? a.currentWatt ?? 0) : 0;
            const safeWatt = Number(a.safeLimitWatts ?? a.safeWatt ?? 1000);
            return {
              name: `${a.name} (${a.type || "Cihaz"})`,
              kw: (watts / 1000).toFixed(2),
              pct: safeWatt > 0 ? Math.min(100, Math.round((watts / safeWatt) * 100)) : 0,
              color: a.isAnomalous ? "var(--danger)" : "var(--volt)",
            };
          })
      : [
          {
            name: "Televizyon",
            kw: "0.00",
            pct: 0,
            color: "var(--volt)",
          },
          {
            name: "Buzdolabı",
            kw: "0.00",
            pct: 0,
            color: "var(--arc)",
          },
          {
            name: "Computer",
            kw: "0.00",
            pct: 0,
            color: "var(--current)",
          },
          {
            name: "Oven",
            kw: "0.00",
            pct: 0,
            color: "var(--text-2)",
          },
        ];

  return (
    <div className="dashboard-page-container">
      {/* 1. Home Selection Chips Bar */}

      <HomeSelector
        homes={homes}
        onAddHomeClick={() => setIsAddHomeModalOpen(true)}
      />

      {/* 2. Top KPI Cards */}

      <div className="dashboard-top-widgets">
        {/* Clock Card */}

        <div className="widget-card glass-panel clock-widget">
          <span className="clock-time mono">
            {timeStr || "20:09"}
          </span>

          <span className="clock-date">
            {dateStr || "25 Temmuz 2026 Cumartesi"}
          </span>
        </div>

        {/* Live Power Card */}

        <div className="widget-card glass-panel stat-widget">
          <div className="widget-icon-box current">
            <svg
              width="18"
              height="18"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
            >
              <polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2" />
            </svg>
          </div>

          <div className="widget-content">
            <span className="widget-label">
              {activeHome
                ? `${activeHome.name} Anlık Tüketim`
                : "Anlık Toplam Tüketim"}
            </span>

            <strong className="widget-value mono">
              {displayKw} kW
            </strong>

            <span className="widget-trend success">
              Canlı Akış
            </span>
          </div>
        </div>

        {/* Usage Card */}

        <div className="widget-card glass-panel stat-widget">
          <div className="widget-icon-box arc">
            <svg
              width="18"
              height="18"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
            >
              <line x1="18" y1="20" x2="18" y2="10" />
              <line x1="12" y1="20" x2="12" y2="4" />
              <line x1="6" y1="20" x2="6" y2="14" />
            </svg>
          </div>

          <div className="widget-content">
            <span className="widget-label">
              Kullanım / Kota
            </span>

            <strong className="widget-value mono">
              {displayKwh.toFixed(1)} kWh
            </strong>

            <span className="widget-sub">
              Kota: {displayQuotaKwh.toFixed(0)} kWh
            </span>
          </div>
        </div>

        {/* Cost Card */}

        <div className="widget-card glass-panel stat-widget">
          <div className="widget-icon-box volt">
            TRY
          </div>

          <div className="widget-content">
            <span className="widget-label">
              Fatura / Bütçe
            </span>

            <strong className="widget-value mono">
              ₺{displayTry.toLocaleString("tr-TR", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
            </strong>

            <span className="widget-sub">
              Bütçe: ₺
              {displayQuotaTry.toLocaleString("tr-TR", { minimumFractionDigits: 0, maximumFractionDigits: 0 })}
            </span>
          </div>
        </div>
      </div>

      {/* 3. Central 3D Street View Hero */}

      <div className="glass-panel house-preview-3d-panel">
        <div className="preview-3d-overlay">
          <span className="overlay-badge mono">
            {activeHome
              ? `${activeHome.name.toUpperCase()}: ${displayKw} kW`
              : `SOKAK TÜKETİMİ: ${displayKw} kW`}
          </span>
        </div>

        <div className="preview-3d-canvas-wrapper">
          <House3D
            homes={homes}
            activeHomeId={selectedHomeId}
            onSelectHome={(home) => handleSelectHome(home)}
          />
        </div>
      </div>

      {/* 4. Streamlined 2-Column Section */}

      <div className="dashboard-main-grid">
        {/* LEFT: 24-Hour Energy Flow LineChart */}

        <div className="glass-panel energy-flow-panel">
          <div className="panel-header">
            <h3>24 Saatlik Enerji Akış Grafiği</h3>

            <span className="mono subtitle">
              Tüketim vs Güneş vs Şebeke
            </span>
          </div>

          <div className="chart-wrapper">
            <ResponsiveContainer width="100%" height={260}>
              <LineChart data={energyFlowData}>
                <XAxis
                  dataKey="hour"
                  stroke="var(--text-3)"
                  fontSize={10}
                />

                <YAxis
                  stroke="var(--text-3)"
                  fontSize={10}
                  unit="kW"
                />

                <Tooltip
                  contentStyle={{
                    background: "rgba(10, 15, 25, 0.94)",
                    borderColor: "var(--panel-border)",
                    borderRadius: "8px",
                    fontSize: "12px",
                  }}
                />

                <Line
                  type="monotone"
                  dataKey="consumption"
                  name="Tüketim"
                  stroke="var(--danger)"
                  strokeWidth={2.5}
                  dot={false}
                />

                <Line
                  type="monotone"
                  dataKey="solar"
                  name="Güneş"
                  stroke="var(--volt)"
                  strokeWidth={2}
                  dot={false}
                />

                <Line
                  type="monotone"
                  dataKey="battery"
                  name="Batarya"
                  stroke="var(--current)"
                  strokeWidth={2}
                  dot={false}
                />

                <Line
                  type="monotone"
                  dataKey="grid"
                  name="Şebeke"
                  stroke="var(--arc)"
                  strokeWidth={1.5}
                  strokeDasharray="4 4"
                  dot={false}
                />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </div>

        {/* RIGHT: Top Consuming Devices */}

        <div className="glass-panel top-devices-widget">
          <div className="panel-header">
            <h3>En Çok Tüketen Cihazlar</h3>

            <button
              type="button"
              className="btn-link"
              onClick={() => navigate("/devices")}
            >
              Tüm Cihazlar →
            </button>
          </div>

          <div className="device-ranking-list">
            {topDevices.map((d, i) => (
              <div key={i} className="ranking-item">
                <div className="item-info">
                  <span className="name">
                    {d.name}
                  </span>

                  <span className="kw mono">
                    {d.kw} kW (%{d.pct})
                  </span>
                </div>

                <div className="ranking-bar-track">
                  <div
                    className="ranking-bar-fill"
                    style={{
                      width: `${d.pct}%`,
                      background: d.color,
                    }}
                  />
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>

      <AddHomeModal
        isOpen={isAddHomeModalOpen}
        onClose={() => setIsAddHomeModalOpen(false)}
        onHomeAdded={() => loadHomes()}
      />
    </div>
  );
}