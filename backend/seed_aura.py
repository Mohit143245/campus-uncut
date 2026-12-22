"""
Seed Neo4j AuraDB Free with UniLens data (supports CSV direct upload — zero local Neo4j needed —
plus optional Student/StudentReview/RatingEvidence copy from local Neo4j Desktop).

Just run:
  python "C:\\Users\\acer\\.gemini\\antigravity\\brain\\f3bfe3cf-fe18-4e32-b281-1e11cbb9f8cd\\scratch\\seed_aura.py"
"""
import csv
import getpass
import os
import sys
from pathlib import Path

try:
    import truststore
    truststore.inject_into_ssl()
except ImportError:
    pass

from neo4j import GraphDatabase

BATCH = 500
DEFAULT_DATA_DIR = Path(r"C:\Users\acer\OneDrive\Desktop\UniLens\data")


def prompt_if_needed(env_name: str, label: str, default: str = "", secret: bool = False) -> str:
    val = (os.environ.get(env_name) or "").strip()
    if not val or "YOUR_" in val.upper():
        prompt = f"{label}" + (f" [{default}]" if default else "") + ": "
        val = (getpass.getpass(prompt) if secret else input(prompt)).strip()
        if not val and default:
            val = default
    if not val or "YOUR_" in val.upper():
        print(f"ERROR: Please provide a real value for {env_name}.")
        sys.exit(1)
    return val


def load_csv_rows(csv_path: Path):
    rows = []
    with csv_path.open("r", encoding="utf-8-sig", errors="replace", newline="") as f:
        for r in csv.DictReader(f):
            clean = {k.strip(): (v.strip() if isinstance(v, str) else v) for k, v in r.items() if k}
            if clean.get("aishe_code"):
                rows.append(clean)
    return rows


def batch_write(dst, label: str, rows: list, cypher: str):
    total = len(rows)
    print(f"[CSV -> Aura] {label}: {total}")
    for i in range(0, total, BATCH):
        chunk = rows[i:i + BATCH]
        dst.run(cypher, rows=chunk).consume()
        done = min(i + BATCH, total)
        if done % 5000 == 0 or done == total:
            print(f"  uploaded {done}/{total} {label}")


def copy_local_nodes(src, dst, label: str, key_prop: str):
    total = src.run(f"MATCH (n:{label}) RETURN count(n) AS c").single()["c"]
    print(f"[Local -> Aura] {label}: {total}")
    skip = 0
    while skip < total:
        rows = [dict(r["props"]) for r in src.run(
            f"MATCH (n:{label}) RETURN properties(n) AS props SKIP $skip LIMIT $lim",
            skip=skip, lim=BATCH
        )]
        if not rows:
            break
        dst.run(
            f"UNWIND $rows AS row MERGE (n:{label} {{{key_prop}: row.{key_prop}}}) SET n = row",
            rows=rows
        ).consume()
        skip += len(rows)
        print(f"  copied {skip}/{total} {label}")


def main():
    print("=== UniLens -> Neo4j AuraDB Seeder ===")
    aura_uri = prompt_if_needed("AURA_URI", "AuraDB URI", default="neo4j+s://8eca2f14.databases.neo4j.io")
    aura_user = prompt_if_needed("AURA_USER", "AuraDB username", default="8eca2f14")
    aura_pass = prompt_if_needed("AURA_PASSWORD", "AuraDB password (input hidden)", secret=True)

    print(f"\nConnecting to Aura ({aura_uri}) as '{aura_user}'...")
    with GraphDatabase.driver(aura_uri, auth=(aura_user, aura_pass)) as aura_drv:
        aura_drv.verify_connectivity()
        print("AuraDB connection OK!\n")

        aura_db = (os.environ.get("AURA_DATABASE") or "").strip() or None
        dst_ctx = aura_drv.session(database=aura_db) if aura_db else aura_drv.session()
        with dst_ctx as dst:
            try:
                db_name = dst.run("CALL db.info() YIELD name RETURN name").single()["name"]
                print(f"AuraDB target database name: {db_name} (set NEO4J_DATABASE={db_name} in Vercel if not 'neo4j')")
            except Exception:
                pass

            dst.run("CREATE CONSTRAINT college_aishe IF NOT EXISTS FOR (c:College) REQUIRE c.aishe_code IS UNIQUE").consume()
            dst.run("CREATE CONSTRAINT university_aishe IF NOT EXISTS FOR (u:University) REQUIRE u.aishe_code IS UNIQUE").consume()
            dst.run("CREATE CONSTRAINT student_email IF NOT EXISTS FOR (s:Student) REQUIRE s.email IS UNIQUE").consume()
            dst.run("CREATE CONSTRAINT review_id IF NOT EXISTS FOR (r:StudentReview) REQUIRE r.id IS UNIQUE").consume()
            dst.run("CREATE INDEX evidence_code IF NOT EXISTS FOR (e:RatingEvidence) ON (e.collegeAisheCode)").consume()

            # 1. Seed Universities & Colleges straight from CSVs (no local Neo4j password needed!)
            uni_csv = DEFAULT_DATA_DIR / "universities.csv"
            col_csv = DEFAULT_DATA_DIR / "colleges.csv"
            if not uni_csv.exists():
                uni_csv = Path(__file__).resolve().parent.parent / "frontend" / "data" / "universities.csv"
                col_csv = Path(__file__).resolve().parent.parent / "frontend" / "data" / "colleges.csv"

            uni_rows = load_csv_rows(uni_csv)
            batch_write(
                dst, "University", uni_rows,
                "UNWIND $rows AS row MERGE (u:University {aishe_code: row.aishe_code}) SET u = row"
            )

            col_rows = load_csv_rows(col_csv)
            batch_write(
                dst, "College", col_rows,
                "UNWIND $rows AS row MERGE (c:College {aishe_code: row.aishe_code}) SET c = row"
            )

            rel_rows = [
                {"c": r["aishe_code"], "u": r["university_aishe_code"]}
                for r in col_rows if r.get("university_aishe_code")
            ]
            batch_write(
                dst, "AFFILIATED_WITH", rel_rows,
                "UNWIND $rows AS row "
                "MATCH (c:College {aishe_code: row.c}), (u:University {aishe_code: row.u}) "
                "MERGE (c)-[:AFFILIATED_WITH]->(u)"
            )

            # 2. Optional: copy Student / StudentReview / RatingEvidence from local Neo4j Desktop
            local_pass = (os.environ.get("LOCAL_NEO4J_PASSWORD") or "").strip()
            if not local_pass and sys.stdin.isatty():
                local_pass = getpass.getpass("\nOptional — Local Neo4j password to copy existing reviews (press Enter to skip): ").strip()
            if local_pass:
                local_uri = os.environ.get("LOCAL_NEO4J_URI", "bolt://127.0.0.1:7687")
                local_user = os.environ.get("LOCAL_NEO4J_USER", "neo4j")
                try:
                    with GraphDatabase.driver(local_uri, auth=(local_user, local_pass)) as local_drv:
                        local_drv.verify_connectivity()
                        with local_drv.session(database="neo4j") as src:
                            copy_local_nodes(src, dst, "Student", "email")
                            copy_local_nodes(src, dst, "StudentReview", "id")
                            copy_local_nodes(src, dst, "RatingEvidence", "id")
                except Exception as exc:
                    print(f"[SKIP] Local review copy skipped ({exc.__class__.__name__}). Colleges & universities are already uploaded!")

            print("\nDone! AuraDB counts:")
            for lbl in ("University", "College", "Student", "StudentReview", "RatingEvidence"):
                cnt = dst.run(f"MATCH (n:{lbl}) RETURN count(n) AS c").single()["c"]
                print(f"  {lbl}: {cnt}")
            rel_cnt = dst.run("MATCH ()-[r:AFFILIATED_WITH]->() RETURN count(r) AS c").single()["c"]
            print(f"  AFFILIATED_WITH: {rel_cnt}")


if __name__ == "__main__":
    main()
