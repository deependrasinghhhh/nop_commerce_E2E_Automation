// TestNG fills these cells in the generated page before calling drawTable().
class TimingData {
    columns = [];
    rows = [];
    addColumn(type, label) { this.columns.push(label); }
    addRows(count) { this.rows = Array.from({length: count}, () => []); }
    setCell(row, column, value) { this.rows[row][column] = value; }
}

class TimingTable {
    constructor(container) { this.container = container; }

    draw({columns, rows}) {
        const table = document.createElement("table");
        table.style.width = "100%";
        const header = table.createTHead().insertRow();
        const body = table.createTBody();
        const render = () => {
            body.replaceChildren();
            for (const values of rows) {
                const row = body.insertRow();
                for (const value of values) row.insertCell().textContent = value;
            }
        };
        columns.forEach((label, index) => {
            const th = document.createElement("th");
            const button = document.createElement("button");
            button.textContent = label;
            button.onclick = () => {
                const asc = th.getAttribute("aria-sort") !== "ascending";
                for (const cell of header.cells) cell.removeAttribute("aria-sort");
                th.setAttribute("aria-sort", asc ? "ascending" : "descending");
                rows.sort((a, b) => {
                    const x = a[index], y = b[index];
                    return (asc ? 1 : -1) * (typeof x === "number" ? x - y : x.localeCompare(y));
                });
                render();
            };
            th.append(button);
            header.append(th);
        });
        render();
        this.container.replaceChildren(table);
    }
}
