"""Turns graphify's graph.json into the small file behind the hidden graph in Settings > About.

Run `graphify update .` first, then `python3 tools/graph_asset.py`. CI does both before each build.
"""
import json
import pathlib

root = pathlib.Path(__file__).resolve().parent.parent
g = json.loads((root / "graphify-out/graph.json").read_text())
keep = {n["id"]: n for n in g["nodes"] if n.get("file_type") == "code" and n.get("source_file", "").startswith("app/src/main/kotlin/")}
index, nodes, groups = {}, [], {}
for i, (key, n) in enumerate(sorted(keep.items())):
    index[key] = i
    group = groups.setdefault(n["source_file"], len(groups))
    nodes.append([n["label"], n["source_file"].rsplit("/", 1)[-1], str(n.get("source_location") or "").lstrip("L"), group])
links = sorted({(index[e["source"]], index[e["target"]], e["relation"]) for e in g["links"] if e["source"] in index and e["target"] in index and e["source"] != e["target"]})
out = root / "app/src/main/assets/graph/graph.js"
out.write_text("window.GRAPH=" + json.dumps({"nodes": nodes, "links": links}, separators=(",", ":"), ensure_ascii=False) + ";\n")
print(f"{len(nodes)} nodes, {len(links)} links")
