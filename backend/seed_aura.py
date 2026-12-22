"""
Copy UniLens graph data from local Neo4j Desktop into Neo4j AuraDB Free.
Copies: :University, :College, :AFFILIATED_WITH, :Student, :StudentReview, :RatingEvidence
Usage (PowerShell):
  $env:LOCAL_NEO4J_PASSWORD="your-local-password"
  $env:AURA_URI="neo4j+s://xxxxxxxx.databases.neo4j.io"
  $env:AURA_PASSWORD="your-aura-password"
  python seed_aura.py
"""
import os
import sys
from neo4j import GraphDatabase

LOCAL_URI = os.environ.get("LOCAL_NEO4J_URI", "bolt://127.0.0.1:7687")
LOCAL_USER = os.environ.get("LOCAL_NEO4J_USER", "neo4j")
LOCAL_PASS = os.environ.get("LOCAL_NEO4J_PASSWORD")

AURA_URI = os.environ.get("AURA_URI")
AURA_USER = os.environ.get("AURA_USER", "neo4j")
AURA_PASS = os.environ.get("AURA_PASSWORD")

if not LOCAL_PASS or not AURA_URI or not AURA_PASS:
    print("Missing required env vars: LOCAL_NEO4J_PASSWORD, AURA_URI, AURA_PASSWORD")
    sys.exit(1)

BATCH = 500


def copy_nodes(src, dst, label, key_prop):
    total = src.run(f"MATCH (n:{label}) RETURN count(n) AS c").single()["c"]
    print(f"[Nodes] {label}: {total}")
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


def copy_affiliations(src, dst):
    total = src.run("MATCH (:College)-[r:AFFILIATED_WITH]->(:University) RETURN count(r) AS c").single()["c"]
    print(f"[Rels] AFFILIATED_WITH: {total}")
    skip = 0
    while skip < total:
        rows = [
            {"c": r["c"], "u": r["u"]}
            for r in src.run(
                "MATCH (c:College)-[:AFFILIATED_WITH]->(u:University) "
                "RETURN c.aishe_code AS c, u.aishe_code AS u SKIP $skip LIMIT $lim",
                skip=skip, lim=BATCH
            )
        ]
        if not rows:
            break
        dst.run(
            "UNWIND $rows AS row "
            "MATCH (c:College {aishe_code: row.c}), (u:University {aishe_code: row.u}) "
            "MERGE (c)-[:AFFILIATED_WITH]->(u)",
            rows=rows
        ).consume()
        skip += len(rows)
        print(f"  copied {skip}/{total} AFFILIATED_WITH")


def main():
    with GraphDatabase.driver(LOCAL_URI, auth=(LOCAL_USER, LOCAL_PASS)) as local_drv, \
         GraphDatabase.driver(AURA_URI, auth=(AURA_USER, AURA_PASS)) as aura_drv:
        with local_drv.session(database="neo4j") as src, aura_drv.session(database="neo4j") as dst:
            # Uniqueness constraints/indexes for fast MERGE & queries
            dst.run("CREATE CONSTRAINT college_aishe IF NOT EXISTS FOR (c:College) REQUIRE c.aishe_code IS UNIQUE").consume()
            dst.run("CREATE CONSTRAINT university_aishe IF NOT EXISTS FOR (u:University) REQUIRE u.aishe_code IS UNIQUE").consume()
            dst.run("CREATE CONSTRAINT student_email IF NOT EXISTS FOR (s:Student) REQUIRE s.email IS UNIQUE").consume()
            dst.run("CREATE CONSTRAINT review_id IF NOT EXISTS FOR (r:StudentReview) REQUIRE r.id IS UNIQUE").consume()
            dst.run("CREATE INDEX evidence_code IF NOT EXISTS FOR (e:RatingEvidence) ON (e.collegeAisheCode)").consume()

            copy_nodes(src, dst, "University", "aishe_code")
            copy_nodes(src, dst, "College", "aishe_code")
            copy_affiliations(src, dst)
            copy_nodes(src, dst, "Student", "email")
            copy_nodes(src, dst, "StudentReview", "id")
            copy_nodes(src, dst, "RatingEvidence", "id")

            print("Done! AuraDB counts:")
            for lbl in ("University", "College", "Student", "StudentReview", "RatingEvidence"):
                cnt = dst.run(f"MATCH (n:{lbl}) RETURN count(n) AS c").single()["c"]
                print(f"  {lbl}: {cnt}")
            rel_cnt = dst.run("MATCH ()-[r:AFFILIATED_WITH]->() RETURN count(r) AS c").single()["c"]
            print(f"  AFFILIATED_WITH: {rel_cnt}")


if __name__ == "__main__":
    main()
