import pandas as pd

file_path = "data/University-ALL UNIVERSITIES.xlsx"

df = pd.read_excel(file_path, header=2)

print("Rows:", len(df))
print("Columns:", list(df.columns))
print(df.head())

# Rename AISHE columns to UniLens names
df = df.rename(columns={
    "Aishe Code": "aishe_code",
    "Name": "name",
    "State": "state",
    "District": "district",
    "Website": "website",
    "Year Of Establishment": "established_year",
    "Location": "location_type",
    "University Type": "university_type",
    "Manegement": "management"
})

# Create CSV
df.to_csv("data/universities.csv", index=False)

print("Created universities.csv")
print("Total universities:", len(df))