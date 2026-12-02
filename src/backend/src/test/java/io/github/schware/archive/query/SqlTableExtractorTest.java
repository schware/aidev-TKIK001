package io.github.schware.archive.query;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 쿼리의 테이블 이름 후보 (TKIK001-D017 답 1·2, D020). Oracle·MS-SQL 문법을 넣었다(D020 답 1). DB 없이 돈다.
 */
class SqlTableExtractorTest {

    final SqlTableExtractor extractor = new SqlTableExtractor();

    @Test
    void joinsSubqueriesCommaJoinsAndSchemaNames() {
        var r = extractor.extract("""
                SELECT o.ID, c.NAME
                FROM SALES.ORDERS o, CUSTOMER_MASTER c
                JOIN ORDER_ITEM i ON i.ORDER_ID = o.ID
                WHERE o.ID IN (SELECT ORDER_ID FROM PAYMENT_LOG)
                """);
        assertThat(r.parsed()).isTrue();
        assertThat(r.tables()).containsExactly("CUSTOMER_MASTER", "ORDER_ITEM", "PAYMENT_LOG", "SALES.ORDERS");
    }

    @Test
    void cteNamesAreNotTables() {
        var r = extractor.extract("""
                WITH recent AS (SELECT * FROM ORDERS WHERE CREATED_AT > SYSDATE - 7)
                SELECT * FROM recent r JOIN CUSTOMERS c ON c.ID = r.CUSTOMER_ID
                """);
        assertThat(r.tables()).containsExactly("CUSTOMERS", "ORDERS");
    }

    @Test
    void commentsAreNotTables() {
        var r = extractor.extract("""
                -- FROM FAKE_TABLE
                /* JOIN OTHER_FAKE */
                SELECT * FROM REAL_TABLE
                """);
        assertThat(r.tables()).containsExactly("REAL_TABLE");
    }

    @Test
    void oracleHintConnectByAndDual() {
        var r = extractor.extract("""
                SELECT /*+ INDEX(e EMP_IDX) */ e.EMPNO, LEVEL
                FROM HR.EMP e
                START WITH e.MGR IS NULL
                CONNECT BY PRIOR e.EMPNO = e.MGR
                """);
        assertThat(r.parsed()).isTrue();
        assertThat(r.tables()).containsExactly("HR.EMP");
    }

    @Test
    void oracleDollarViewsAreLeftOutBecauseTagRuleRejectsDollar() {
        var r = extractor.extract("SELECT s.SID FROM V$SESSION s JOIN APP_USER u ON u.SID = s.SID");
        assertThat(r.tables()).containsExactly("APP_USER");
    }

    @Test
    void msSqlBracketsTopNolockAndGo() {
        var r = extractor.extract("""
                SELECT TOP 10 o.Id FROM [dbo].[Orders] o WITH (NOLOCK)
                INNER JOIN [dbo].[Order_Item] i ON i.OrderId = o.Id
                GO
                UPDATE dbo.Customers SET Name = 'x' WHERE Id = 1
                GO
                """);
        assertThat(r.parsed()).isTrue();
        assertThat(r.tables()).containsExactly("dbo.Customers", "dbo.Order_Item", "dbo.Orders");
    }

    @Test
    void msSqlTempTablesAreLeftOut() {
        var r = extractor.extract("SELECT * INTO #tmp FROM dbo.Orders; SELECT * FROM #tmp");
        assertThat(r.tables()).doesNotContain("#tmp").contains("dbo.Orders");
    }

    @Test
    void duplicatesIgnoringCaseAreMerged() {
        var r = extractor.extract("SELECT * FROM ORDERS a JOIN orders b ON a.ID = b.ID");
        assertThat(r.tables()).hasSize(1);
    }

    @Test
    void unparsableSqlGivesEmptyListAndParsedFalse() {
        var r = extractor.extract("SELEC FROM WHERE ((");
        assertThat(r.parsed()).isFalse();
        assertThat(r.tables()).isEmpty();
    }

    @Test
    void blankSqlGivesEmptyList() {
        assertThat(extractor.extract("  ").tables()).isEmpty();
        assertThat(extractor.extract(null).tables()).isEmpty();
    }
}
