#!/usr/bin/env python3
import csv
import sys

import matplotlib.pyplot as plt


source, target = sys.argv[1:3]
with open(source, newline="", encoding="utf-8") as handle:
    rows = list(csv.DictReader(handle))

fig, axes = plt.subplots(1, 2, figsize=(11, 4.5))
for mode, label in (("local", "In-process"), ("rmi-loopback", "Java RMI loopback")):
    points = [row for row in rows if row["mode"] == mode]
    workers = [int(row["workers"]) for row in points]
    axes[0].plot(workers, [float(row["mean_latency_ms"]) for row in points], marker="o", label=label)
    axes[1].plot(workers, [float(row["throughput_per_sec"]) for row in points], marker="o", label=label)

axes[0].set(title="Mean latency by client worker count", xlabel="Concurrent client workers", ylabel="Mean latency (ms)")
axes[1].set(title="Throughput by client worker count", xlabel="Concurrent client workers", ylabel="Requests / second")
for axis in axes:
    axis.set_xticks([1, 2, 4, 8, 16])
    axis.grid(True, alpha=0.3)
    axis.legend()
fig.tight_layout()
fig.savefig(target, dpi=160)
print(f"PERFORMANCE_GRAPH_WRITTEN path={target}")
