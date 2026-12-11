import math
import os
import struct
import sys
import unicodedata
import osmium

PBF, OUT_GRAPH, OUT_NAMES = sys.argv[1:4]
BLOCKED = {"footway", "path", "cycleway", "steps", "pedestrian", "bridleway", "corridor", "construction", "proposed"}

def norm(value):
    value = unicodedata.normalize("NFKD", value.lower().replace("ё", "е"))
    return " ".join("".join(c if c.isalnum() else " " for c in value).split())

def distance(a, b):
    lat1, lon1 = a
    lat2, lon2 = b
    x = math.radians(lon2 - lon1) * math.cos(math.radians((lat1 + lat2) / 2))
    y = math.radians(lat2 - lat1)
    return 6371000.0 * math.sqrt(x * x + y * y)

class Builder(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.index = {}
        self.coords = []
        self.edges = []
        self.names = {}
        self.street_ru = {}
        self.pending_addresses = []

    def node(self, node):
        if not node.location.valid():
            return
        tags = node.tags
        label = tags.get("name:ru") or tags.get("name")
        street = tags.get("addr:street")
        house = tags.get("addr:housenumber")
        city = tags.get("addr:city") or tags.get("addr:place")
        if street:
            self.pending_addresses.append((city, street, house, node.location.lat, node.location.lon))
        elif label and tags.get("place"):
            self.add_name(label, node.location.lat, node.location.lon)

    def way(self, way):
        points = [(n.ref, n.location.lat, n.location.lon) for n in way.nodes if n.location.valid()]
        if not points:
            return
        tags = way.tags
        original_name = tags.get("name")
        russian_name = tags.get("name:ru")
        label = russian_name or original_name
        if original_name and russian_name:
            self.street_ru[norm(original_name)] = russian_name
        street = tags.get("addr:street")
        house = tags.get("addr:housenumber")
        city = tags.get("addr:city") or tags.get("addr:place")
        if street:
            middle = points[len(points) // 2]
            self.pending_addresses.append((city, street, house, middle[1], middle[2]))
        elif label and tags.get("highway"):
            middle = points[len(points) // 2]
            self.add_name(label, middle[1], middle[2])
        highway = tags.get("highway")
        if not highway or highway in BLOCKED or len(points) < 2:
            return
        oneway = tags.get("oneway") in {"yes", "1", "true"} or highway == "motorway"
        reverse = tags.get("oneway") == "-1"
        for left, right in zip(points, points[1:]):
            a = self.node_index(*left)
            b = self.node_index(*right)
            meters = max(1.0, distance(self.coords[a], self.coords[b]))
            if reverse:
                self.edges.append((b, a, meters))
            else:
                self.edges.append((a, b, meters))
                if not oneway:
                    self.edges.append((b, a, meters))

    def node_index(self, ref, lat, lon):
        found = self.index.get(ref)
        if found is not None:
            return found
        found = len(self.coords)
        self.index[ref] = found
        self.coords.append((lat, lon))
        return found

    def add_name(self, label, lat, lon):
        key = norm(label)
        if len(key) >= 3 and key not in self.names:
            self.names[key] = (label.replace("\t", " "), lat, lon)

    def finish_addresses(self):
        for city, street, house, lat, lon in self.pending_addresses:
            russian_street = self.street_ru.get(norm(street), street)
            russian_city = self.street_ru.get(norm(city), city) if city else city
            display = " ".join(x for x in (russian_city, russian_street, house) if x)
            original = " ".join(x for x in (city, street, house) if x)
            self.add_name(display, lat, lon)
            original_key = norm(original)
            if original_key and original_key not in self.names:
                self.names[original_key] = (display.replace("\t", " "), lat, lon)

b = Builder()
b.apply_file(PBF, locations=True, idx="flex_mem")
b.finish_addresses()
adj = [[] for _ in b.coords]
for source, target, meters in b.edges:
    adj[source].append((target, meters))
with open(OUT_GRAPH, "wb") as out:
    out.write(b"ERG1")
    out.write(struct.pack(">ii", len(b.coords), sum(map(len, adj))))
    for lat, lon in b.coords:
        out.write(struct.pack(">ff", lat, lon))
    offset = 0
    for links in adj:
        out.write(struct.pack(">i", offset))
        offset += len(links)
    out.write(struct.pack(">i", offset))
    for links in adj:
        for target, meters in links:
            out.write(struct.pack(">if", target, meters))
with open(OUT_NAMES, "w", encoding="utf-8", newline="\n") as out:
    for key, (label, lat, lon) in sorted(b.names.items()):
        out.write(f"{key}\t{label}\t{lat:.7f}\t{lon:.7f}\n")
print(f"nodes={len(b.coords)} edges={sum(map(len, adj))} names={len(b.names)} graph={os.path.getsize(OUT_GRAPH)}")
